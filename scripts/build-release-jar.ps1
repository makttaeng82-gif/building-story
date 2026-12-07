param(
    [Parameter(Mandatory = $true)]
    [string]$Version,
    [string]$JdkHome = "C:\Users\maktt\.jdks\openjdk-21.0.2"
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$cleanVersion = $Version.Trim().TrimStart('v', 'V')
$versionFile = Join-Path $root 'src\main\resources\game-version.properties'

$lines = Get-Content -LiteralPath $versionFile
$updated = $lines | ForEach-Object {
    if ($_ -match '^version=') { "version=$cleanVersion" } else { $_ }
}
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($versionFile, (($updated -join "`r`n") + "`r`n"), $utf8NoBom)

$previousJavaHome = $env:JAVA_HOME
Push-Location -LiteralPath $root
try {
    if (Test-Path -LiteralPath $JdkHome) {
        $env:JAVA_HOME = $JdkHome
    }
    & .\gradlew.bat bootJar --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'bootJar failed.' }

    $jar = @(Get-ChildItem -LiteralPath 'build/libs' -Filter '*.jar' -File |
        Where-Object { $_.Name -notlike '*-plain.jar' })
    if ($jar.Count -ne 1) { throw 'Expected one Spring Boot jar in build/libs.' }

    $outDir = Join-Path $root 'build\release'
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
    $outJar = Join-Path $outDir ("building-story-v$cleanVersion.jar")
    Copy-Item -LiteralPath $jar[0].FullName -Destination $outJar -Force

    Write-Output ""
    Write-Output "=== 릴리스 JAR 생성 완료 ==="
    Write-Output "파일: $outJar"
    Write-Output "GitHub Release 태그: v$cleanVersion"
    Write-Output "업로드 페이지: https://github.com/makttaeng82-gif/building-story/releases/new?tag=v$cleanVersion"
} finally {
    $env:JAVA_HOME = $previousJavaHome
    Pop-Location
}
