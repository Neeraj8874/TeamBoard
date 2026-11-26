# Runs the backend on the host with the dev profile (Mode B). Needs infra.ps1 and keys.ps1 first.
. "$PSScriptRoot/common.ps1"
Import-TeamBoardEnv
$env:TEAMBOARD_JWT_KEY_DIR = Join-Path $SecretsDir 'jwt'
# The host ports chosen in .env for the Docker infra are what the host-run backend must use.
$env:TEAMBOARD_DB_PORT = $env:POSTGRES_PORT ?? '5432'
$env:TEAMBOARD_REDIS_PORT = $env:REDIS_PORT ?? '6379'
$env:TEAMBOARD_PORT = $env:BACKEND_PORT ?? '8080'
$env:TEAMBOARD_MAIL_PORT = $env:MAILPIT_SMTP_PORT ?? '1025'
Invoke-Gradle bootRun '--args=--spring.profiles.active=dev'
