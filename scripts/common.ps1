# Shared helpers for scripts/*.ps1 (PowerShell 7.4+). Dot-source it: . "$PSScriptRoot/common.ps1"
#Requires -Version 7.4
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$script:RootDir = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$script:SecretsDir = Join-Path $RootDir '.secrets'
$script:KeysEnvFile = Join-Path $SecretsDir 'keys.env'
$script:MinGradleJavaVersion = 17

function Stop-WithError([string] $Message) {
    Write-Error "error: $Message" -ErrorAction Continue
    exit 1
}

function Write-Step([string] $Message) {
    Write-Host "==> $Message"
}

function Assert-Command([string] $Name) {
    if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) {
        Stop-WithError "'$Name' is required but not installed. See docs/LOCAL_DEVELOPMENT.md."
    }
}

function Assert-EnvFile {
    if (-not (Test-Path (Join-Path $RootDir '.env'))) {
        Stop-WithError '.env not found. Run: Copy-Item .env.example .env (then edit the passwords)'
    }
}

function Assert-Keys {
    if (-not (Test-Path $KeysEnvFile)) { Stop-WithError 'signing keys not found. Run: ./scripts/keys.ps1' }
}

function Import-DotEnv([string] $Path) {
    foreach ($line in Get-Content $Path) {
        if ($line -match '^\s*#' -or $line -notmatch '=') { continue }
        $name, $value = $line -split '=', 2
        [Environment]::SetEnvironmentVariable($name.Trim(), $value)
    }
}

function Import-TeamBoardEnv {
    Assert-EnvFile
    Assert-Keys
    Import-DotEnv (Join-Path $RootDir '.env')
    Import-DotEnv $KeysEnvFile
}

# Gradle itself needs Java 17+; the build then provisions JDK 21 through its toolchain.
function Assert-GradleJava {
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java' } else { 'java' }
    if (-not (Get-Command $java -ErrorAction SilentlyContinue)) {
        Stop-WithError 'Java not found. Install JDK 21 and set JAVA_HOME.'
    }
    $settings = & $java -XshowSettings:properties -version 2>&1 | Out-String
    $version = [int](($settings | Select-String 'java.specification.version = (\d+)').Matches[0].Groups[1].Value)
    if ($version -lt $MinGradleJavaVersion) {
        Stop-WithError "Java $version found; Gradle needs $MinGradleJavaVersion+ (JDK 21 recommended). Set JAVA_HOME."
    }
}

function Invoke-Compose {
    Assert-Command docker
    Push-Location $RootDir
    try { docker compose @args; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE } }
    finally { Pop-Location }
}

function Invoke-Gradle {
    Assert-GradleJava
    $wrapper = if ($IsWindows) { './gradlew.bat' } else { './gradlew' }
    Push-Location (Join-Path $RootDir 'backend')
    try { & $wrapper @args; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE } }
    finally { Pop-Location }
}

# The frontend needs Node.js 20+ (see docs/LOCAL_DEVELOPMENT.md).
$script:MinNodeMajor = 20

function Assert-Node {
    Assert-Command node
    Assert-Command npm
    $major = [int](& node -p 'process.versions.node.split(".")[0]')
    if ($major -lt $MinNodeMajor) { Stop-WithError "Node.js $(node --version) found; the frontend needs $MinNodeMajor+." }
}

# Runs npm in frontend/, installing dependencies first when they are missing.
function Invoke-FrontendNpm {
    Assert-Node
    $frontend = Join-Path $RootDir 'frontend'
    Push-Location $frontend
    try {
        if (-not (Test-Path (Join-Path $frontend 'node_modules'))) { npm ci --no-audit --no-fund; if ($LASTEXITCODE) { exit $LASTEXITCODE } }
        npm @args
        if ($LASTEXITCODE) { exit $LASTEXITCODE }
    } finally {
        Pop-Location
    }
}
