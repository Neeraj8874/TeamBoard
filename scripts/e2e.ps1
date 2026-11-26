# Playwright E2E against the running Docker stack (up.ps1), which seeds the demo data.
# Every request reaches the backend from nginx's address, so the per-IP rate-limit buckets are
# reset first; otherwise a few local runs within an hour would exhaust the signup limit.
. "$PSScriptRoot/common.ps1"
$envFile = Join-Path $RootDir '.env'
if (Test-Path $envFile) { Import-DotEnv $envFile }
if (-not $env:E2E_BASE_URL) { $env:E2E_BASE_URL = "http://localhost:$($env:FRONTEND_PORT ?? '5173')" }
if (-not $env:E2E_MAILPIT_URL) { $env:E2E_MAILPIT_URL = "http://localhost:$($env:MAILPIT_UI_PORT ?? '8025')" }
try { Invoke-WebRequest "$($env:E2E_BASE_URL)/healthz" -UseBasicParsing | Out-Null } catch { Stop-WithError "The stack is not running at $($env:E2E_BASE_URL). Run: ./scripts/up.ps1" }
Invoke-Compose exec -T redis sh -c 'redis-cli --scan --pattern "tb:rl:*" | xargs -r redis-cli del' | Out-Null
Invoke-FrontendNpm exec -- playwright install chromium
Invoke-FrontendNpm run e2e -- @args
