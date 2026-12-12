param([string]$InstallerVersion, [switch]$TestUpgrade)

$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '../..')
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
# Reserve 100 attempts per run and roll over every 600 runs.
if ($env:GITHUB_ACTIONS -eq 'true') {
    $run = [long]$env:GITHUB_RUN_NUMBER
    $attempt = [int]$env:GITHUB_RUN_ATTEMPT
    if ($run -lt 1 -or $attempt -lt 1 -or $attempt -gt 100) { throw 'Invalid Actions run or attempt.' }
    $minor = 1 + [math]::Floor(($run - 1) / 600)
    $build = (($run - 1) % 600) * 100 + $attempt
    $version = "1.$minor.$build"
} elseif ($InstallerVersion) {
    $version = $InstallerVersion
} else {
    $version = $jarVersion
}
if ($version -notmatch '^(0|[1-9][0-9]{0,2})[.](0|[1-9][0-9]{0,2})[.](0|[1-9][0-9]{0,4})$' -or
    [version]$version -le [version]'1.0.0' -or ([version]$version).Major -gt 255 -or
    ([version]$version).Minor -gt 255 -or ([version]$version).Build -gt 65535) {
    throw "Invalid Windows upgrade version: $version"
}
Write-Host "Packaging JAR $jarVersion as Windows release $version (UpgradeCode $upgradeId)"
if (Test-Path "dist/ITHelpDesk-$version.exe") { throw 'Use a higher -InstallerVersion for a new local build.' }
& mvn -B clean verify org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies '-DincludeScope=runtime' '-DoutputDirectory=target/input'
if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed.' }
Copy-Item "target/$jar" target/input/
foreach ($pattern in @('javafx-graphics-*-win.jar','javafx-controls-*-win.jar','javafx-fxml-*-win.jar','sqlite-jdbc-*.jar')) {
    if (!(Test-Path "target/input/$pattern")) { throw "Missing runtime dependency $pattern" }
}
& $package --type app-image --dest target/image --input target/input --name ITHelpDesk --app-version $version --main-jar $jar --main-class ticketingsystem.Launcher --vendor 'Group 4'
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
& $package --type exe --dest dist --app-image $image --app-version $version @identity
if ($LASTEXITCODE -ne 0) { throw 'Installer creation failed.' }
$exe = Get-Item "dist/ITHelpDesk-$version.exe"
(Get-FileHash $exe.FullName -Algorithm SHA256).Hash | Set-Content "$($exe.FullName).sha256" -Encoding ascii

if ($TestUpgrade) {
    if ($env:GITHUB_ACTIONS -ne 'true' -or $env:HELPDESK_RUNNER -ne 'github-hosted') {
        throw 'The installation test is restricted to disposable GitHub-hosted runners.'
    }
    if ($upgradeId -ne '248df849-45cc-489a-960c-f5ebbc13747d') { throw 'UpgradeCode differs from 1.0.0.' }
    # Exercise the same MSI settings as the EXE, without interactive installer dialogs.
    $dbPath = Join-Path $env:LOCALAPPDATA 'ITHelpDesk/helpdesk.db'
    function Get-HelpDeskVersions {
        Get-ItemProperty -ErrorAction SilentlyContinue 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*' |
            Where-Object DisplayName -eq 'ITHelpDesk' | ForEach-Object { $_.DisplayVersion }
    }
    if ((Test-Path $dbPath) -or @(Get-HelpDeskVersions).Count) { throw 'Expected a clean test profile.' }
    function Install-TestPackage([string]$source, [string]$release) {
        & $package --type msi --dest target/upgrade --app-image $source --app-version $release @identity
        if ($LASTEXITCODE -ne 0) { throw "MSI packaging failed for $release" }
        $msi = (Resolve-Path "target/upgrade/ITHelpDesk-$release.msi").Path
        $log = Join-Path $PWD "target/upgrade/$release.log"
        $result = Start-Process msiexec.exe -Wait -PassThru -ArgumentList "/i `"$msi`" /qn /norestart /L*v `"$log`""
        if ($result.ExitCode -ne 0) { throw "MSI $release failed, exit code $($result.ExitCode). See $log" }
        $versions = @(Get-HelpDeskVersions)
        if ($versions.Count -ne 1 -or $versions[0] -ne $release) {
            throw "Expected one installation at $release. Found: $versions"
        }
        Write-Host "Verified installed version $release"
    }
    # Reconstruct the old installer identity using the current payload.
    & $package --type app-image --dest target/baseline --input target/input --name ITHelpDesk --app-version 1.0.0 --main-jar $jar --main-class ticketingsystem.Launcher --vendor 'Group 4'
    if ($LASTEXITCODE -ne 0) { throw 'Baseline packaging failed.' }
    Install-TestPackage (Resolve-Path 'target/baseline/ITHelpDesk').Path '1.0.0'
    $env:UPGRADE_TEST_SECRET = [guid]::NewGuid().ToString()
    try {
        & java -cp 'target/input/*' packaging/windows/UpgradeProbe.java seed $dbPath
        if ($LASTEXITCODE -ne 0) { throw 'Could not create the upgrade fixture.' }
        $before = (Get-FileHash $dbPath).Hash
        Install-TestPackage $image $version
        if ((Get-FileHash $dbPath).Hash -ne $before) { throw 'Installer changed the SQLite file.' }
        & java -cp 'target/input/*' packaging/windows/UpgradeProbe.java verify $dbPath
        if ($LASTEXITCODE -ne 0) { throw 'Upgrade data validation failed.' }
    } finally {
        Remove-Item Env:UPGRADE_TEST_SECRET -ErrorAction SilentlyContinue
    }
}
