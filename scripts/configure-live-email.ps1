param([switch]$Gmail)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$local = Join-Path $project '.local'
$mode = if ($Gmail) { 'gmail' } else { 'resend' }
$senderPrompt = if ($Gmail) { 'Gmail sender address' } else { 'Email address on your verified Resend domain' }
$sender = (Read-Host $senderPrompt).Trim()
if ($sender -notmatch '^[^\s<>@]+@[^\s<>@]+\.[^\s<>@]+$') {
    throw 'Enter a valid sender email address.'
}
$domain = ($sender -split '@')[-1]
if (!$Gmail -and $domain -match '^(gmail\.com|outlook\.com|hotmail\.com|live\.com|yahoo\.com|icloud\.com|proton\.me|protonmail\.com)$') {
    throw 'Use a sender address on a domain you own and have verified in Resend. A personal inbox address can receive OTPs.'
}
if ($Gmail -and $domain -ne 'gmail.com') { throw 'Enter a @gmail.com sender address.' }
$keyPrompt = if ($Gmail) { 'Google app password' } else { 'Resend API key' }
$key = Read-Host $keyPrompt -AsSecureString
if ($key.Length -eq 0) { throw 'A credential is required.' }

New-Item -ItemType Directory -Force $local | Out-Null
$from = if ($Gmail) { $sender } else { "RailEase <$sender>" }
@{ mode = $mode; sender = $from; encryptedKey = (ConvertFrom-SecureString $key) } |
    ConvertTo-Json | Set-Content -LiteralPath (Join-Path $local 'otp-email.json') -Encoding utf8
Write-Output 'Live email settings saved for this Windows account. Restart RailEase with start-local.ps1.'

