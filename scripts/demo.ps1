# Self-checking security demo against the running stack (up.ps1). See docs/DEMO.md.
. "$PSScriptRoot/common.ps1"
Assert-Node
$envFile = Join-Path $RootDir '.env'
if (Test-Path $envFile) { Import-DotEnv $envFile }
$base = if ($args.Count -gt 0) { $args[0] } else { "http://localhost:$($env:FRONTEND_PORT ?? '5173')" }
node (Join-Path $RootDir 'scripts/demo.mjs') $base
exit $LASTEXITCODE
