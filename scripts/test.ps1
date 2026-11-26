# Unit, slice and architecture tests (no Docker needed), then the frontend tests (Vitest).
. "$PSScriptRoot/common.ps1"
Invoke-Gradle test @args
Invoke-FrontendNpm test
