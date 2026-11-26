# Installs the repository's pre-commit hook through Husky (frontend/.husky/pre-commit): the
# backend Spotless check plus lint-staged (ESLint + Prettier) on staged frontend files.
. "$PSScriptRoot/common.ps1"
Invoke-FrontendNpm --version | Out-Null
Push-Location $RootDir
try { & (Join-Path $RootDir 'frontend/node_modules/.bin/husky') frontend/.husky } finally { Pop-Location }
Write-Step "Git hooks installed (core.hooksPath=$(git -C $RootDir config core.hooksPath))"
