# Starts PostgreSQL, Redis and Mailpit only (Mode B: run the backend from your IDE).
. "$PSScriptRoot/common.ps1"
Assert-EnvFile
Invoke-Compose -f docker-compose.infra.yml up -d --wait
Write-Step 'Infrastructure is up (ports: see .env and docs/LOCAL_DEVELOPMENT.md)'
