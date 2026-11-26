param([string]$Maven = 'mvn.cmd')
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    & $Maven '-Dmaven.repo.local=.local/m2' -B package
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
} finally { Pop-Location }
