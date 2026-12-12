$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '../..')
if (!(Get-Command candle.exe) -or !(Get-Command light.exe)) { throw 'Install WiX Toolset 3.14 and add its bin folder to PATH.' }
$package = Join-Path $env:JAVA_HOME 'bin/jpackage.exe'
if (!(Test-Path $package)) { throw 'Select a Windows x64 JDK 17 with JAVA_HOME.' }
$version = ([xml](Get-Content pom.xml -Raw)).project.version
$jar = "IT-Desktop-Ticketing-System-$version.jar"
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
& $package --type exe --dest dist --app-image $image --name ITHelpDesk --app-version $version --vendor 'Group 4' --win-per-user-install --win-menu --win-shortcut --win-upgrade-uuid 248df849-45cc-489a-960c-f5ebbc13747d
if ($LASTEXITCODE -ne 0) { throw 'Installer creation failed.' }
$exe = Get-Item "dist/ITHelpDesk-$version.exe"
(Get-FileHash $exe.FullName -Algorithm SHA256).Hash | Set-Content "$($exe.FullName).sha256" -Encoding ascii
