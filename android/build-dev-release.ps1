$ErrorActionPreference = 'Stop'
$projectDir = $PSScriptRoot
$jdk = Get-ChildItem -LiteralPath (Join-Path $projectDir '.toolchain') -Directory -Filter 'jdk-17*' | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17 not found. See README.md.' }
if (-not (Test-Path (Join-Path $projectDir '.signing/dev-release.properties'))) { throw 'Local dev test signing config not found. See README.md.' }
$env:JAVA_HOME = $jdk.FullName
$env:ANDROID_HOME = 'D:\Android\Sdk'
$env:GRADLE_USER_HOME = Join-Path $projectDir '.gradle-home'
& (Join-Path $projectDir 'gradlew.bat') :app:assembleDevRelease --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
