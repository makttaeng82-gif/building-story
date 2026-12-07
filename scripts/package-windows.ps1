param(
    [string]$JdkHome = $env:JAVA_HOME
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not $JdkHome) {
    throw 'Set JAVA_HOME or pass -JdkHome with a JDK 21 or later.'
}
$JdkHome = (Resolve-Path -LiteralPath $JdkHome).Path
$jpackage = Join-Path $JdkHome 'bin/jpackage.exe'
if (-not (Test-Path -LiteralPath $jpackage -PathType Leaf)) {
    throw "jpackage.exe was not found under $JdkHome"
}

$previousJavaHome = $env:JAVA_HOME
Push-Location -LiteralPath $root
try {
    $env:JAVA_HOME = $JdkHome
    & .\gradlew.bat bootJar
    if ($LASTEXITCODE -ne 0) { throw 'bootJar failed.' }

    $jar = @(Get-ChildItem -LiteralPath 'build/libs' -Filter '*.jar' -File |
        Where-Object { $_.Name -notlike '*-plain.jar' })
    if ($jar.Count -ne 1) { throw 'Expected one Spring Boot jar in build/libs.' }

    $destination = Join-Path $root ('build/windows/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
    $inputDirectory = Join-Path $destination 'input'
    New-Item -ItemType Directory -Path $inputDirectory | Out-Null
    Copy-Item -LiteralPath $jar[0].FullName -Destination $inputDirectory
    & $jpackage --type app-image --name BuildingStory --input $inputDirectory `
        --dest $destination --main-jar $jar[0].Name --arguments '--desktop'
    if ($LASTEXITCODE -ne 0) { throw 'jpackage failed.' }

    $image = Join-Path $destination 'BuildingStory'
    $zip = Join-Path $destination 'BuildingStory-Windows.zip'
    Compress-Archive -LiteralPath $image -DestinationPath $zip
    Write-Output (Join-Path $image 'BuildingStory.exe')
    Write-Output $zip
} finally {
    $env:JAVA_HOME = $previousJavaHome
    Pop-Location
}
