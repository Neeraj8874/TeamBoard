# Builds and starts the full stack in Docker (Mode A).
. "$PSScriptRoot/common.ps1"
Assert-EnvFile
Assert-Keys
Invoke-Compose up -d --build --wait
Write-Step 'TeamBoard is up (ports: see .env and docs/LOCAL_DEVELOPMENT.md)'
