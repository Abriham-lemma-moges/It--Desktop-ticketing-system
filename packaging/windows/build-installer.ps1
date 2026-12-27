param([string]$InstallerVersion, [switch]$TestUpgrade)

$ErrorActionPreference = 'Stop'
# Resolve helper files beside this script, independent of the Actions working directory.
function Resolve-InstallerSource([string]$Name) {
    $path = Join-Path $PSScriptRoot $Name
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) {
        throw "Missing packaging/windows/$Name in this checkout. Expected file: $path"
    }
    $source = Get-Item -LiteralPath $path
    if ($source.Length -eq 0) { throw "Empty installer source: $path" }
    Write-Host "Installer source: $($source.FullName) ($($source.Length) bytes)"
    return $source.FullName
}

$iconSource = Resolve-InstallerSource 'nexus-apex.ico'
$preserveSource = Resolve-InstallerSource 'PreserveDatabase.cs'
if ($TestUpgrade) { $probeSource = Resolve-InstallerSource 'UpgradeProbe.java' }
Set-Location -LiteralPath (Join-Path $PSScriptRoot '../..')
if (!(Get-Command candle.exe) -or !(Get-Command light.exe)) { throw 'Install WiX Toolset 3.14 and add its bin folder to PATH.' }
$package = Join-Path $env:JAVA_HOME 'bin/jpackage.exe'
if (!(Test-Path $package)) { throw 'Select a Windows x64 JDK 17 with JAVA_HOME.' }
$jarVersion = ([xml](Get-Content pom.xml -Raw)).project.version
$jar = "IT-Desktop-Ticketing-System-$jarVersion.jar"

# Keep the original product family and per-user scope across all releases.
$upgradeId = '248df849-45cc-489a-960c-f5ebbc13747d'
$identity = @('--name','ITHelpDesk','--vendor','Group 4','--win-per-user-install',
              '--win-menu','--win-shortcut','--win-upgrade-uuid',$upgradeId)

# MSI compares three numeric fields (255.255.65535 maximum).
# NEXUS APEX local release 1.5.0; hosted builds must upgrade it.
# Reserve 100 attempts per run and roll over every 600 runs.
$baseMinor = 5
if ($env:GITHUB_ACTIONS -eq 'true') {
    $run = [long]$env:GITHUB_RUN_NUMBER
    $attempt = [int]$env:GITHUB_RUN_ATTEMPT
    if ($run -lt 1 -or $attempt -lt 1 -or $attempt -gt 100) { throw 'Invalid Actions run or attempt.' }
    $minor = $baseMinor + [math]::Floor(($run - 1) / 600)
    $build = (($run - 1) % 600) * 100 + $attempt
    $version = "1.$minor.$build"
} elseif ($InstallerVersion) {
    $version = $InstallerVersion
} else {
    $version = "1.$baseMinor.0"
}
if ($version -notmatch '^(0|[1-9][0-9]{0,2})[.](0|[1-9][0-9]{0,2})[.](0|[1-9][0-9]{0,4})$' -or
    [version]$version -le [version]'1.0.0' -or ([version]$version).Major -gt 255 -or
    ([version]$version).Minor -gt 255 -or ([version]$version).Build -gt 65535) {
    throw "Invalid Windows upgrade version: $version"
}
Write-Host "Packaging JAR $jarVersion as Windows release $version (UpgradeCode $upgradeId)"
if ((Test-Path "dist/ITHelpDesk-$version.exe") -or (Test-Path "dist/ITHelpDesk-$version-portable.zip")) { throw 'Use a higher -InstallerVersion for a new local build.' }
& mvn -B clean verify '-Dhelpdesk.nativeTest=true' org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies '-DincludeScope=runtime' '-DoutputDirectory=target/input'
if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed.' }
Copy-Item "target/$jar" target/input/
foreach ($pattern in @('javafx-graphics-*-win.jar','javafx-controls-*-win.jar','javafx-fxml-*-win.jar','sqlite-jdbc-*.jar')) {
    if (!(Test-Path "target/input/$pattern")) { throw "Missing runtime dependency $pattern" }
}
& $package --type app-image --dest target/image --input target/input --name ITHelpDesk --app-version $version --main-jar $jar --main-class ticketingsystem.Launcher --vendor 'Group 4' --icon $iconSource --description 'IT Help Desk Ticketing System'
if ($LASTEXITCODE -ne 0) { throw 'Application image creation failed.' }
$image = (Resolve-Path 'target/image/ITHelpDesk').Path
if (!(Test-Path "$image/runtime/bin/server/jvm.dll")) { throw 'Bundled JVM missing.' }

# The native launcher can own a different PID from the JavaFX window.
# Require an application-generated receipt after normal JavaFX shutdown.
$testData = Join-Path $env:TEMP ("helpdesk-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $testData | Out-Null
$db = Join-Path $testData 'helpdesk.db'
$receipt = Join-Path $testData 'passed'
$start = [System.Diagnostics.ProcessStartInfo]::new()
$start.FileName = Join-Path $image 'ITHelpDesk.exe'
$start.WorkingDirectory = $image
$start.UseShellExecute = $false
$start.Environment['HELPDESK_SMOKE_DIR'] = $testData
Write-Host "Testing $($start.FileName) with isolated database $db"
$proc = $null
try {
    $proc = [System.Diagnostics.Process]::Start($start)
    Write-Host "Launcher PID $($proc.Id)"
    if (!$proc.WaitForExit(60000)) {
        $proc.Refresh()
        throw "Startup timed out. Launcher window handle=$($proc.MainWindowHandle), database exists=$(Test-Path $db)"
    }
    Write-Host "Launcher exit code $($proc.ExitCode)"
    if ($proc.ExitCode -ne 0) { throw "Packaged application failed with exit code $($proc.ExitCode)." }
    if (!(Test-Path -LiteralPath $receipt -PathType Leaf)) { throw 'Missing JavaFX/SQLite verification receipt.' }
    if (!(Test-Path -LiteralPath $db -PathType Leaf)) { throw "SQLite database missing at $db" }
    $size = (Get-Item -LiteralPath $db).Length
    if ($size -le 0) { throw 'SQLite database is empty.' }
    Write-Host "Verified application startup and shutdown. SQLite size: $size bytes."
} finally {
    if ($proc) {
        if (!$proc.HasExited) { $proc.Kill($true); $null = $proc.WaitForExit(5000) }
        $proc.Dispose()
    }
    foreach ($name in 'startup.log','failure.log') {
        $log = Join-Path $testData $name
        if (Test-Path -LiteralPath $log) { Get-Content -LiteralPath $log | Write-Host }
    }
    if (!(Test-Path (Join-Path $testData 'startup.log'))) {
        Write-Warning 'No Java startup log. Inspect native launcher, JVM loading and application classpath.'
        Get-Content "$image/app/ITHelpDesk.cfg" -ErrorAction SilentlyContinue | Write-Host
    }
}
# jpackage removes the old per-user installation tree during a major upgrade.
# Embed the migration in BOTH shipping EXE and test MSI, before that removal.
$resources = (New-Item -ItemType Directory -Path target/installer-resources -Force).FullName
$helper = Join-Path $resources 'PreserveDatabase.exe'
$csc = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
$testSource = Resolve-InstallerSource 'PreserveDatabaseTest.cs'
$fixture = (New-Item -ItemType Directory -Path target/migration-test).FullName
$installed = (New-Item -ItemType Directory -Path (Join-Path $fixture 'ITHelpDesk')).FullName
$portable = (New-Item -ItemType Directory -Path (Join-Path $fixture 'Portable')).FullName
$testExe = Join-Path $installed 'ITHelpDesk.exe'
& $csc /nologo /target:exe /main:PreserveDatabaseTest "/out:$testExe" $preserveSource $testSource
if ($LASTEXITCODE -ne 0) { throw 'Cannot compile migration tests.' }
Copy-Item -LiteralPath $testExe -Destination $portable
& $testExe $fixture installed
if ($LASTEXITCODE -ne 0) { throw 'Installed launcher guard failed.' }
& (Join-Path $portable 'ITHelpDesk.exe') $fixture portable
if ($LASTEXITCODE -ne 0) { throw 'Portable launcher and migration tests failed.' }
& $csc /nologo /target:winexe "/out:$helper" "$preserveSource"
if ($LASTEXITCODE -ne 0) { throw 'Cannot build the SQLite preservation helper.' }
& "$env:JAVA_HOME/bin/jmod.exe" extract --dir target/jpackage-module "$env:JAVA_HOME/jmods/jdk.jpackage.jmod"
if ($LASTEXITCODE -ne 0) { throw 'Cannot extract the Java 17 Windows installer template.' }
$template = Get-Content 'target/jpackage-module/classes/jdk/jpackage/internal/resources/main.wxs' -Raw
if (!$template.Contains('<InstallExecuteSequence>') -or !$template.Contains('<RemoveExistingProducts ')) {
    throw 'Unsupported WiX template. Refusing to build without pre-upgrade migration.'
}
$binary = [Security.SecurityElement]::Escape($helper)
$hook = @"
<Binary Id="PreserveDatabaseExe" SourceFile="$binary" />
    <CustomAction Id="PreserveHelpDeskDatabase" BinaryKey="PreserveDatabaseExe"
                  ExeCommand="migrate" Execute="immediate" Return="check" />
    <InstallExecuteSequence>
      <Custom Action="PreserveHelpDeskDatabase" Before="RemoveExistingProducts">NOT Installed</Custom>
"@
$template.Replace('<InstallExecuteSequence>', $hook) |
    Set-Content (Join-Path $resources 'main.wxs') -Encoding utf8
$migrationOptions = @('--resource-dir', $resources)
& $package --type exe --dest dist --app-image $image --app-version $version @identity @migrationOptions --icon $iconSource
if ($LASTEXITCODE -ne 0) { throw 'Installer creation failed.' }
$exe = Get-Item "dist/ITHelpDesk-$version.exe"
(Get-FileHash $exe.FullName -Algorithm SHA256).Hash | Set-Content "$($exe.FullName).sha256" -Encoding ascii

$portableZip = Join-Path $PWD "dist/ITHelpDesk-$version-portable.zip"
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($image, $portableZip,
    [IO.Compression.CompressionLevel]::Optimal, $true)
(Get-FileHash $portableZip -Algorithm SHA256).Hash | Set-Content "$portableZip.sha256" -Encoding ascii

if ($TestUpgrade) {
    if ($env:GITHUB_ACTIONS -ne 'true' -or $env:HELPDESK_RUNNER -ne 'github-hosted') {
        throw 'The installation test is restricted to disposable GitHub-hosted runners.'
    }
    if ($upgradeId -ne '248df849-45cc-489a-960c-f5ebbc13747d') { throw 'UpgradeCode differs from 1.0.0.' }
    # Exercise the same MSI settings as the EXE, without interactive installer dialogs.
    $legacyDir = Join-Path $env:LOCALAPPDATA 'ITHelpDesk'
    $legacyDb = Join-Path $legacyDir 'helpdesk.db'
    $dbPath = Join-Path $env:LOCALAPPDATA 'ITHelpDeskData/helpdesk.db'
    # Query MSI directly. Add/Remove Programs entries are optional and registry-view dependent.
    Add-Type -TypeDefinition @'
using System;
using System.Text;
using System.ComponentModel;
using System.Collections.Generic;
using System.Runtime.InteropServices;

public sealed class HelpDeskMsi {
    [DllImport("msi.dll", CharSet=CharSet.Unicode)]
    static extern uint MsiEnumRelatedProducts(string family, uint reserved, uint index, StringBuilder code);
    [DllImport("msi.dll", CharSet=CharSet.Unicode)]
    static extern uint MsiEnumProductsEx(string code, string sid, uint contexts, uint index,
        StringBuilder found, out uint context, StringBuilder owner, ref uint length);
    [DllImport("msi.dll", CharSet=CharSet.Unicode)]
    static extern uint MsiGetProductInfoEx(string code, string sid, uint context, string property,
        StringBuilder value, ref uint length);
    [DllImport("msi.dll", CharSet=CharSet.Unicode)]
    static extern uint MsiOpenDatabase(string path, IntPtr readOnly, out uint db);
    [DllImport("msi.dll", CharSet=CharSet.Unicode)]
    static extern uint MsiDatabaseOpenView(uint db, string sql, out uint view);
    [DllImport("msi.dll")] static extern uint MsiViewExecute(uint view, uint parameters);
    [DllImport("msi.dll")] static extern uint MsiViewFetch(uint view, out uint record);
    [DllImport("msi.dll", CharSet=CharSet.Unicode)]
    static extern uint MsiRecordGetString(uint record, uint field, StringBuilder value, ref uint length);
    [DllImport("msi.dll")] static extern uint MsiCloseHandle(uint handle);

    static void Check(uint rc, string operation) {
        if (rc != 0) throw new Win32Exception((int)rc, operation + " failed, MSI error " + rc);
    }

    public static Dictionary<string,string> Metadata(string path) {
        uint db = 0, view = 0, record = 0;
        var result = new Dictionary<string,string>();
        try {
            Check(MsiOpenDatabase(path, IntPtr.Zero, out db), "Open database");
            Check(MsiDatabaseOpenView(db, "SELECT `Property`, `Value` FROM `Property`", out view), "Read properties");
            Check(MsiViewExecute(view, 0), "Execute property query");
            for (;;) {
                uint rc = MsiViewFetch(view, out record);
                if (rc == 259) break;
                Check(rc, "Fetch property");
                try {
                    uint size = 256;
                    var key = new StringBuilder((int)size);
                    Check(MsiRecordGetString(record, 1, key, ref size), "Read key");
                    string name = key.ToString();
                    if (name == "ProductCode" || name == "ProductVersion" || name == "UpgradeCode"
                            || name == "ALLUSERS" || name == "MSIINSTALLPERUSER") {
                        size = 256;
                        var value = new StringBuilder((int)size);
                        Check(MsiRecordGetString(record, 2, value, ref size), "Read " + name);
                        result[name] = value.ToString();
                    }
                } finally { MsiCloseHandle(record); }
            }
            return result;
        } finally {
            if (view != 0) MsiCloseHandle(view);
            if (db != 0) MsiCloseHandle(db);
        }
    }

    public static string[] Related(string family) {
        var codes = new List<string>();
        for (uint i=0; ; i++) {
            var code = new StringBuilder(39);
            uint rc = MsiEnumRelatedProducts(family, 0, i, code);
            if (rc == 259) return codes.ToArray();
            Check(rc, "Enumerate upgrade family");
            codes.Add(code.ToString());
        }
    }

    public string ProductCode, Version, State, Owner;
    public uint Context;

    static string Info(string code, uint context, string property) {
        uint length = 256;
        var value = new StringBuilder((int)length);
        Check(MsiGetProductInfoEx(code, null, context, property, value, ref length), "Read " + code + " " + property);
        return value.ToString();
    }

    public static HelpDeskMsi[] Registrations(string code) {
        var products = new List<HelpDeskMsi>();
        // Null SID selects the invoking user. 7 includes both user contexts and machine.
        for (uint i=0; ; i++) {
            var found = new StringBuilder(39);
            uint context, length = 256;
            var sid = new StringBuilder((int)length);
            uint rc = MsiEnumProductsEx(code, null, 7, i, found, out context, sid, ref length);
            if (rc == 259) return products.ToArray();
            Check(rc, "Enumerate contexts for " + code);
            string state = Info(code, context, "State");
            products.Add(new HelpDeskMsi { ProductCode=found.ToString(), Context=context,
                Owner=sid.ToString(), State=state,
                Version=state == "5" ? Info(code, context, "VersionString") : "not installed" });
        }
    }
}
'@
    $family = ([guid]$upgradeId).ToString('B').ToUpperInvariant()
    $knownCodes = [System.Collections.Generic.HashSet[string]]::new()
    $runnerSid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    Write-Host "MSI UpgradeCode=$family runner SID=$runnerSid"
    if ((Test-Path $legacyDb) -or (Test-Path $dbPath) -or [HelpDeskMsi]::Related($family).Length) {
        throw 'Expected a clean test profile.'
    }

    function Assert-HelpDeskRegistration([object[]]$Rows, $Code, $Release, $Sid) {
        if ($Rows.Count -ne 1) { throw "Expected exactly one MSI registration for $Release, found $($Rows.Count)." }
        $row = $Rows[0]
        if ($row.ProductCode -ne $Code -or $row.State -ne '5') { throw "Expected installed MSI product $Code." }
        if ($row.Context -notin 1,2 -or $row.Owner -ne $Sid) { throw 'Expected per-user installation for this runner.' }
        if ([version]$row.Version -ne [version]$Release) { throw "Expected $Release, found $($row.Version)." }
    }
    function Install-TestPackage([string]$source, [string]$release) {
        # The simulated 1.0.0 must use the original installer without the new hook.
        $options = @()
        if ($release -ne '1.0.0') { $options = $migrationOptions }
        & $package --type msi --dest target/upgrade --app-image $source --app-version $release @identity @options
        if ($LASTEXITCODE -ne 0) { throw "MSI packaging failed for $release" }
        $msi = (Resolve-Path "target/upgrade/ITHelpDesk-$release.msi").Path
        $log = Join-Path $PWD "target/upgrade/$release.log"
        $meta = [HelpDeskMsi]::Metadata($msi)
        $code = ([guid]$meta['ProductCode']).ToString('B').ToUpperInvariant()
        Write-Host "MSI $msi ProductCode=$code UpgradeCode=$($meta['UpgradeCode']) ProductVersion=$($meta['ProductVersion']) ALLUSERS=$($meta['ALLUSERS']) MSIINSTALLPERUSER=$($meta['MSIINSTALLPERUSER'])"
        if ([guid]$meta['UpgradeCode'] -ne [guid]$family -or [version]$meta['ProductVersion'] -ne [version]$release) {
            throw "Unexpected MSI family or package version for $release."
        }
        if (!$knownCodes.Add($code) -or [HelpDeskMsi]::Registrations($code).Length) {
            throw "Reused or already installed ProductCode $code."
        }
        try {
            $result = Start-Process msiexec.exe -Wait -PassThru -ArgumentList "/i `"$msi`" /qn /norestart /L*v `"$log`""
            Write-Host "msiexec $release exit=$($result.ExitCode), log=$log"
            if ($result.ExitCode -ne 0) { throw "MSI $release failed with $($result.ExitCode)." }

            # Also check both known ProductCodes explicitly, including the old one after upgrade.
            $codes = @($knownCodes) + @([HelpDeskMsi]::Related($family))
            $rows = @(foreach ($id in ($codes | Sort-Object -Unique)) {
                $products = [HelpDeskMsi]::Registrations($id)
                Write-Host "ProductCode=$id registrations=$($products.Length)"
                foreach ($product in $products) {
                    Write-Host "Version=$($product.Version) state=$($product.State) context=$($product.Context) SID=$($product.Owner)"
                    $product
                }
            })
            Assert-HelpDeskRegistration -Rows $rows -Code $code -Release $release -Sid $runnerSid
            Write-Host "Verified per-user installation $release."
        } catch {
            $migrationLog = Join-Path $env:TEMP 'ITHelpDesk-migration.log'
            if (Test-Path $migrationLog) { Get-Content $migrationLog | Write-Host }
            if (Test-Path $log) {
                Select-String -Path $log -Pattern 'PreserveHelpDeskDatabase|Return value 3|Installation success or error status|FindRelatedProducts|RemoveExistingProducts|ALLUSERS =|MSIINSTALLPERUSER =' |
                    Select-Object -Last 20 | ForEach-Object { Write-Host $_.Line }
            }
            throw
        }
    }
    # Reconstruct the old installer identity using the current payload.
    & $package --type app-image --dest target/baseline --input target/input --name ITHelpDesk --app-version 1.0.0 --main-jar $jar --main-class ticketingsystem.Launcher --vendor 'Group 4' --icon $iconSource --description 'IT Help Desk Ticketing System'
    if ($LASTEXITCODE -ne 0) { throw 'Baseline packaging failed.' }
    Install-TestPackage (Resolve-Path 'target/baseline/ITHelpDesk').Path '1.0.0'
    $env:UPGRADE_TEST_SECRET = [guid]::NewGuid().ToString()
    try {
        # Only the baseline uses the historical path override. Verification uses the app default.
        & java "-Dhelpdesk.data=$legacyDir" -cp 'target/input/*' "$probeSource" seed $legacyDb
        if ($LASTEXITCODE -ne 0) { throw 'Could not create the upgrade fixture.' }
        $before = (Get-FileHash -LiteralPath $legacyDb -Algorithm SHA256).Hash
        Write-Host "Verified baseline database at $legacyDb. Expect migrated file at $dbPath."
        if (Test-Path $dbPath) { throw 'Unexpected target database before upgrade.' }
        Install-TestPackage $image $version
        Write-Host "After upgrade: legacy exists=$(Test-Path $legacyDb) data exists=$(Test-Path $dbPath)"
        if (!(Test-Path -LiteralPath $dbPath -PathType Leaf)) { throw "Missing migrated database: $dbPath" }
        if ((Get-FileHash -LiteralPath $dbPath -Algorithm SHA256).Hash -ne $before) { throw 'Installer changed the SQLite file.' }
        & java -cp 'target/input/*' "$probeSource" verify $dbPath
        if ($LASTEXITCODE -ne 0) { throw 'Upgrade data validation failed.' }
    } finally {
        Remove-Item Env:UPGRADE_TEST_SECRET -ErrorAction SilentlyContinue
    }
}
