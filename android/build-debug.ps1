$ErrorActionPreference = 'Stop'
$projectDir = $PSScriptRoot
$jdk = Get-ChildItem -LiteralPath (Join-Path $projectDir '.toolchain') -Directory -Filter 'jdk-17*' | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17 not found. See README.md.' }
$env:JAVA_HOME = $jdk.FullName
$env:ANDROID_HOME = 'D:\Android\Sdk'
$env:GRADLE_USER_HOME = Join-Path $projectDir '.gradle-home'
New-Item -ItemType Directory -Force -Path $env:GRADLE_USER_HOME | Out-Null
& (Join-Path $projectDir 'gradlew.bat') :app:assembleDevDebug --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
