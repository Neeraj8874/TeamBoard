# Stops every container of the stack. Data volumes are kept (see reset-db.ps1).
. "$PSScriptRoot/common.ps1"
Invoke-Compose down
