# Runs the SPA dev server on http://localhost:5173 (Mode B). Vite proxies /api, /oauth2 and
# /login/oauth2 to the host-run backend (backend.ps1).
. "$PSScriptRoot/common.ps1"
$envFile = Join-Path $RootDir '.env'
if (Test-Path $envFile) { Import-DotEnv $envFile }
$env:TEAMBOARD_BACKEND_URL = "http://localhost:$($env:BACKEND_PORT ?? '8080')"
Invoke-FrontendNpm run dev
