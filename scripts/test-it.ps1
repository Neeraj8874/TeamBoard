# Integration tests against PostgreSQL and Redis in Testcontainers (Docker required).
. "$PSScriptRoot/common.ps1"
Assert-Command docker
Invoke-Gradle integrationTest @args
