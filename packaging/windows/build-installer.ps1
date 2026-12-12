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

# Use a fresh directory for the smoke check. Never touch the developer's real database.
$testData = Join-Path $env:TEMP ("helpdesk-" + [guid]::NewGuid())
$oldLocal = $env:LOCALAPPDATA
try {
    $env:LOCALAPPDATA = $testData
    $proc = Start-Process "$image/ITHelpDesk.exe" -PassThru
    $db = Join-Path $testData 'ITHelpDesk/helpdesk.db'
    for ($attempt=0; $attempt -lt 60; $attempt++) {
        Start-Sleep -Seconds 1
        $proc.Refresh()
        if ($proc.HasExited) { throw 'Packaged launcher exited unexpectedly.' }
        if (($proc.MainWindowHandle -ne 0) -and (Test-Path $db) -and ((Get-Item $db).Length -gt 0)) { break }
    }
    if ($attempt -eq 60) { throw 'First window or SQLite file missing.' }
    if (!$proc.CloseMainWindow() -or !$proc.WaitForExit(15000)) { throw 'Application did not shut down normally.' }
} finally {
    $env:LOCALAPPDATA = $oldLocal
    if ($proc -and !$proc.HasExited) { $proc.Kill() }
}
& $package --type exe --dest dist --app-image $image --name ITHelpDesk --app-version $version --vendor 'Group 4' --win-per-user-install --win-menu --win-shortcut --win-upgrade-uuid 248df849-45cc-489a-960c-f5ebbc13747d
if ($LASTEXITCODE -ne 0) { throw 'Installer creation failed.' }
$exe = Get-Item "dist/ITHelpDesk-$version.exe"
(Get-FileHash $exe.FullName -Algorithm SHA256).Hash | Set-Content "$($exe.FullName).sha256" -Encoding ascii
