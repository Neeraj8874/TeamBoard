# Follows logs of all services, or of the services given as arguments.
. "$PSScriptRoot/common.ps1"
Invoke-Compose logs -f --tail=200 @args
