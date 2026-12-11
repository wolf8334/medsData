$ErrorActionPreference = 'Stop'
$projectDir = $PSScriptRoot
$jdk = Get-ChildItem -LiteralPath (Join-Path $projectDir '.toolchain') -Directory -Filter 'jdk-17*' | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17 not found. See README.md.' }
# The production app lets the owner set the HTTPS URL in its Config screen on first launch.
if (-not (Test-Path (Join-Path $projectDir '.signing/prod-release.properties')) -or
    -not (Test-Path (Join-Path $projectDir '.signing/prod-release.jks'))) { throw 'Production signing key is not configured.' }
$env:JAVA_HOME = $jdk.FullName
$env:ANDROID_HOME = 'D:\Android\Sdk'
$env:GRADLE_USER_HOME = Join-Path $projectDir '.gradle-home'
& (Join-Path $projectDir 'gradlew.bat') :app:assembleProdRelease --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
