param([int]$Port = 18081, [switch]$DemoEmail)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$local = Join-Path $project '.local'
$emailConfig = Join-Path $local 'otp-email.json'
if ($DemoEmail) {
    $env:RAILEASE_OTP_MODE = 'demo'
} elseif (Test-Path -LiteralPath $emailConfig) {
    $emailSettings = Get-Content -LiteralPath $emailConfig -Raw | ConvertFrom-Json
    $env:RAILEASE_OTP_FROM = $emailSettings.sender
    $credential = [Net.NetworkCredential]::new('', (ConvertTo-SecureString $emailSettings.encryptedKey)).Password
    if ($emailSettings.mode -eq 'gmail') {
        $env:RAILEASE_OTP_MODE = 'gmail'
        $env:RAILEASE_OTP_APP_PASSWORD = $credential
    } else {
        $env:RAILEASE_OTP_MODE = 'resend'
        $env:RAILEASE_OTP_API_KEY = $credential
    }
} elseif (!$env:RAILEASE_OTP_MODE) {
    $env:RAILEASE_OTP_MODE = 'demo'
}
Write-Host "RailEase email mode: $env:RAILEASE_OTP_MODE"
if ($env:RAILEASE_OTP_MODE -eq 'demo' -and !$env:RAILEASE_OTP_DEMO_FILE) {
    $env:RAILEASE_OTP_DEMO_FILE = Join-Path $local 'verification-inbox.log'
}
$env:RAILEASE_DB_URL = 'jdbc:mysql://127.0.0.1:33306/railease_app?sslMode=REQUIRED'
$env:RAILEASE_DB_USER = 'railease_app'
$secret = Get-Content (Join-Path $local 'app.secret') -Raw
$env:RAILEASE_DB_PASSWORD = [Net.NetworkCredential]::new('', (ConvertTo-SecureString $secret.Trim())).Password
$client = [Net.Sockets.TcpClient]::new()
try { $client.Connect('127.0.0.1',33306) } catch [Net.Sockets.SocketException] { }
$mysqlRunning = $client.Connected
$client.Dispose()
if (!$mysqlRunning) {
    $mysql = 'C:\Program Files\MySQL\MySQL Server 26.10\bin\mysqld.exe'
    $data = Resolve-Path (Join-Path $local 'mysql-data')
    $logPath = Join-Path $local 'mysql.log'
    $options = '--no-defaults --datadir="{0}" --port=33306 --bind-address=127.0.0.1 --mysqlx=OFF --log-error="{1}"' -f $data,$logPath
    Start-Process $mysql -WindowStyle Hidden -ArgumentList $options
}
& (Join-Path $PSScriptRoot 'run-tomcat.ps1') -Port $Port
