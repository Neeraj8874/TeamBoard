# Loads the demo data (dev profile only; idempotent). The backend seeds on start-up, so this
# restarts the Docker backend and waits until it is healthy. In Mode B, restart backend.ps1.
. "$PSScriptRoot/common.ps1"
Import-TeamBoardEnv
if (($env:TEAMBOARD_DOCKER_PROFILE ?? 'dev') -ne 'dev') { Stop-WithError 'Demo data exists only in the dev profile (TEAMBOARD_DOCKER_PROFILE=dev).' }
Invoke-Compose up -d --wait backend
Invoke-Compose restart backend
Invoke-Compose up -d --wait backend
Write-Step 'Demo data loaded. Accounts: docs/LOCAL_DEVELOPMENT.md (password TeamBoard-demo-2026)'
