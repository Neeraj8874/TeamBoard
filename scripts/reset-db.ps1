# DESTROYS the local database volume and recreates an empty database. -Yes skips the prompt.
param([switch] $Yes)
. "$PSScriptRoot/common.ps1"
Assert-EnvFile
if (-not $Yes) {
    $answer = Read-Host 'This deletes ALL local TeamBoard database data. Type "reset" to continue'
    if ($answer -ne 'reset') { Stop-WithError 'aborted' }
}
Invoke-Compose -f docker-compose.infra.yml rm --stop --force postgres
docker volume rm --force teamboard_postgres-data | Out-Null
Invoke-Compose -f docker-compose.infra.yml up -d --wait postgres
Write-Step 'Database recreated. Flyway migrates it the next time the backend starts.'
