$ErrorActionPreference = 'Stop'
$projectDir = $PSScriptRoot
$jar = Join-Path $projectDir '..\target\medsdata-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path $jar)) { throw 'Backend JAR not found. Build the Maven project first.' }
$password = Read-Host 'Test database password' -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($password)
try { $env:MySQLPWD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
$localConfig = Join-Path $projectDir 'config\dev.local.properties'
if (Test-Path $localConfig) {
    $gateLine = Get-Content $localConfig | Where-Object { $_ -match '^gateEntry=' } | Select-Object -First 1
    if ($gateLine) { $env:APP_GATE_ENTRY = $gateLine.Substring('gateEntry='.Length) }
}
$url = 'jdbc:mysql://localhost:3306/medsdata_android_test?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'
try { & 'C:\Program Files\Zulu\zulu-26\bin\java.exe' -jar $jar "--spring.datasource.url=$url" }
finally { Remove-Item Env:MySQLPWD -ErrorAction SilentlyContinue }
