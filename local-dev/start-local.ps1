<#
.SYNOPSIS
    Builds and starts the Claims API and the Claims UI in local Docker containers.

.DESCRIPTION
    1. Reads the API settings and checks that none is missing.
    2. Builds the API WAR with Maven (online when credentials are set, otherwise offline).
    3. Builds the Angular production bundle for pit-claim-ui.
    4. Builds the Docker images from the existing Dockerfiles and starts the containers.

    API settings: the names come from the claims-api "environment" list in
    docker-compose.local.yml. Each value is taken, in this order of precedence, from:
      1. a shell environment variable of the same name, set before running the script;
      2. the local overrides in local-config/claims-api.env;
      3. the properties file given by -PropertiesFile (static.properties by default).
    The values are passed to docker compose as environment variables of this process only and
    are removed again when the script ends. They are never written to another file or printed.

    Start the "oc port-forward" to the dev Postgres before running this script.

.PARAMETER PropertiesFile
    Properties file holding the API settings and secrets. Defaults to
    cirras-claims-api/cirras-claims-api-server/src/test/resources/static.properties.

.PARAMETER Offline
    Forces Maven to build offline from the local Maven repository, even when credentials are set.

    By default Maven builds online with settings.xml, reading the credentials from the environment
    variables REPO_LOGIN, REPO_PASSWORD, OPENSHIFT_REPO_LOGIN, OPENSHIFT_REPO_PASSWORD,
    GH_PKG_REPO_LOGIN and GH_PKG_REPO_PASSWORD. If any of them is not set, the script prints a
    warning and builds offline.

.PARAMETER Down
    Stops and removes the containers, then exits.

.PARAMETER Logs
    Follows the logs of the running containers, without building anything.

.EXAMPLE
    .\local-dev\start-local.ps1
    .\local-dev\start-local.ps1 -Offline
    .\local-dev\start-local.ps1 -Logs
    .\local-dev\start-local.ps1 -Down
#>
[CmdletBinding()]
param(
    [switch]$Offline,
    [switch]$Down,
    [switch]$Logs,
    [string]$PropertiesFile
)

$ErrorActionPreference = 'Stop'

$repoRoot      = Split-Path -Parent $PSScriptRoot
$composeFile   = Join-Path $PSScriptRoot 'docker-compose.local.yml'
$envTemplate   = Join-Path $PSScriptRoot 'claims-api.env.template'
$envDir        = Join-Path $repoRoot 'local-config'
$overridesFile = Join-Path $envDir 'claims-api.env'
$apiPom        = Join-Path $repoRoot 'cirras-claims-api\pom.xml'
$uiDir         = Join-Path $repoRoot 'pit-claim-ui\angular'
if (-not $PropertiesFile) {
    $PropertiesFile = Join-Path $repoRoot 'cirras-claims-api\cirras-claims-api-server\src\test\resources\static.properties'
}

# Settings the API can start without. WEBADE_PASSWORD is only referenced by deploy-tools/setenv.sh;
# TIME_ZONE feeds TZ, which has a default in docker-compose.local.yml.
$optionalSettings = @('WEBADE_PASSWORD', 'TIME_ZONE')

function Write-Step([string]$message) {
    Write-Host ''
    Write-Host "==> $message" -ForegroundColor Cyan
}

function Invoke-Checked([string]$stepName, [scriptblock]$command) {
    & $command
    if ($LASTEXITCODE -ne 0) {
        throw "Step failed: $stepName (exit code $LASTEXITCODE)."
    }
}

function Invoke-Compose([string[]]$arguments) {
    & docker compose -f $composeFile @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "docker compose $($arguments -join ' ') failed (exit code $LASTEXITCODE)."
    }
}

# Reads "KEY=value" and "KEY: value" lines into an ordered dictionary. Skips comments and keys
# that are not plain identifiers (such as application.version). Strips matching surrounding quotes.
function Read-Settings([string]$path) {
    $values = [ordered]@{}
    foreach ($line in Get-Content -LiteralPath $path) {
        if ($line -match '^\s*[#!]') { continue }
        if ($line -match '^\s*([A-Za-z0-9_]+)\s*[:=]\s*(.*?)\s*$') {
            $value = $Matches[2]
            if ($value.Length -ge 2 -and (($value.StartsWith("'") -and $value.EndsWith("'")) -or ($value.StartsWith('"') -and $value.EndsWith('"')))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            $values[$Matches[1]] = $value
        }
    }
    return $values
}

# Returns the names in the claims-api "environment" list that have no value in the Compose file,
# plus TIME_ZONE, which the Compose file uses to set TZ.
function Get-ApiSettingNames {
    $json = & docker compose -f $composeFile config --no-interpolate --format json
    if ($LASTEXITCODE -ne 0) {
        throw "docker compose could not read $composeFile."
    }
    $environment = ($json | Out-String | ConvertFrom-Json).services.'claims-api'.environment
    $names = @($environment | Where-Object { $_ -notmatch '=' })
    return $names + @('TIME_ZONE')
}

# Resolves every API setting and sets it as an environment variable of this process.
# Returns the names set, so that they can be removed again. Never prints a value.
function Import-ApiSettings {
    if (-not (Test-Path $PropertiesFile)) {
        throw "Properties file not found: $PropertiesFile"
    }
    $properties = Read-Settings $PropertiesFile
    $overrides  = Read-Settings $overridesFile
    $names      = Get-ApiSettingNames

    $emptyOverrides = @($overrides.Keys | Where-Object { -not $overrides[$_] })
    if ($emptyOverrides.Count -gt 0) {
        throw "Empty settings in ${overridesFile}: $($emptyOverrides -join ', '). Give them a value or remove them."
    }
    $unknownOverrides = @($overrides.Keys | Where-Object { $names -notcontains $_ })
    if ($unknownOverrides.Count -gt 0) {
        Write-Host "WARNING: Not API settings, ignored: $($unknownOverrides -join ', ') (in $overridesFile)." -ForegroundColor Yellow
    }

    $set = @(); $fromShell = @(); $fromOverrides = @(); $fromProperties = 0; $missing = @(); $unset = @()
    foreach ($name in $names) {
        if ([Environment]::GetEnvironmentVariable($name, 'Process')) {
            $fromShell += $name
            continue
        }
        if ($overrides.Contains($name)) {
            $value = $overrides[$name]; $fromOverrides += $name
        } elseif ($properties.Contains($name) -and $properties[$name]) {
            $value = $properties[$name]; $fromProperties++
        } elseif ($optionalSettings -contains $name) {
            $unset += $name
            continue
        } else {
            $missing += $name
            continue
        }
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
        $set += $name
    }

    if ($missing.Count -gt 0) {
        foreach ($name in $set) { [Environment]::SetEnvironmentVariable($name, $null, 'Process') }
        throw "Missing API settings: $($missing -join ', '). Add them to $PropertiesFile."
    }

    Write-Host "  $fromProperties from $(Split-Path -Leaf $PropertiesFile)"
    Write-Host "  $($fromOverrides.Count) local overrides from $(Split-Path -Leaf $overridesFile): $($fromOverrides -join ', ')"
    if ($fromShell.Count -gt 0) { Write-Host "  $($fromShell.Count) from the shell environment: $($fromShell -join ', ')" }
    if ($unset.Count -gt 0)     { Write-Host "  Not set (optional): $($unset -join ', ')" }
    return $set
}

# --- Prerequisites ---
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'Docker is not installed or not on the PATH. Start Docker Desktop and try again.'
}
# Windows PowerShell 5.1 turns error output of a native command into a terminating error under
# 'Stop' when it is redirected. Relax the preference for this check and decide by the exit code.
$previousPreference = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& docker info 2>&1 | Out-Null
$dockerExitCode = $LASTEXITCODE
$ErrorActionPreference = $previousPreference
if ($dockerExitCode -ne 0) {
    throw 'Docker is not running. Start Docker Desktop and try again.'
}

if ($Down) {
    Write-Step 'Stopping and removing the local containers'
    Invoke-Compose @('down')
    return
}

if ($Logs) {
    Invoke-Compose @('logs', '-f')
    return
}

if (-not (Test-Path $overridesFile)) {
    New-Item -ItemType Directory -Force -Path $envDir | Out-Null
    Copy-Item $envTemplate $overridesFile
    Write-Host "Created $overridesFile from the template. Edit it to change the local overrides." -ForegroundColor Yellow
}

# Read the settings before the long builds, so a missing setting fails fast.
Write-Step 'Reading API settings'
$settingsSet = Import-ApiSettings

try {
    foreach ($tool in @('mvn', 'npm')) {
        if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
            throw "$tool is not installed or not on the PATH."
        }
    }

    # --- 1. Build the API WAR ---
    Write-Step 'Building cirras-claims-api (Maven)'
    $mvnArgs = @('-f', $apiPom, 'clean', 'install', '-DskipTests')
    $credentialVars = 'REPO_LOGIN', 'REPO_PASSWORD', 'OPENSHIFT_REPO_LOGIN', 'OPENSHIFT_REPO_PASSWORD', 'GH_PKG_REPO_LOGIN', 'GH_PKG_REPO_PASSWORD'
    $missingCredentials = @($credentialVars | Where-Object { -not [Environment]::GetEnvironmentVariable($_) })
    $buildOffline = $Offline
    if (-not $Offline -and $missingCredentials.Count -gt 0) {
        Write-Host "WARNING: Maven credentials not set: $($missingCredentials -join ', ')." -ForegroundColor Yellow
        Write-Host 'WARNING: Building offline from the local Maven repository. Newer SNAPSHOT dependencies are not downloaded.' -ForegroundColor Yellow
        $buildOffline = $true
    }
    if ($buildOffline) {
        Write-Host 'Maven mode: offline'
        $mvnArgs = @('-o') + $mvnArgs
    } else {
        Write-Host 'Maven mode: online (settings.xml)'
        $mvnArgs = @(
            "--settings=$(Join-Path $repoRoot 'settings.xml')",
            "-Drepo.login=$env:REPO_LOGIN", "-Drepo.password=$env:REPO_PASSWORD",
            "-DopenshiftRepo.login=$env:OPENSHIFT_REPO_LOGIN", "-DopenshiftRepo.password=$env:OPENSHIFT_REPO_PASSWORD",
            "-DghPkgRepo.login=$env:GH_PKG_REPO_LOGIN", "-DghPkgRepo.password=$env:GH_PKG_REPO_PASSWORD"
        ) + $mvnArgs
    }
    Invoke-Checked 'Maven build of cirras-claims-api' { & mvn @mvnArgs }

    # --- 2. Build the Angular bundle ---
    Write-Step 'Building pit-claim-ui (npm run build.prod)'
    Push-Location $uiDir
    try {
        # npm writes node_modules\.package-lock.json only after a successful install. Reinstall when it
        # is missing (no install yet, or an earlier install failed) or older than package-lock.json.
        $installedLock = Join-Path $uiDir 'node_modules\.package-lock.json'
        $projectLock   = Join-Path $uiDir 'package-lock.json'
        if (-not (Test-Path $installedLock) -or
            (Get-Item $installedLock).LastWriteTime -lt (Get-Item $projectLock).LastWriteTime) {
            Invoke-Checked 'npm ci for pit-claim-ui' { & npm ci }
        } else {
            Write-Host 'node_modules is up to date with package-lock.json; skipping npm ci.'
        }
        Invoke-Checked 'npm run build.prod for pit-claim-ui' { & npm run build.prod }
    } finally {
        Pop-Location
    }

    # --- 3. Build the images and start the containers ---
    Write-Step 'Building images and starting containers'
    Invoke-Compose @('up', '--build', '-d')
    Invoke-Compose @('ps')
} finally {
    # The script runs in the caller's PowerShell session: remove the settings it set, so that they
    # do not linger there and do not shadow changed files on the next run.
    foreach ($name in $settingsSet) { [Environment]::SetEnvironmentVariable($name, $null, 'Process') }
}

Write-Host ''
Write-Host 'Local environment is starting:' -ForegroundColor Green
Write-Host '  API: http://localhost:8443/cirras-claims-api/v1  (plain HTTP; OpenShift adds TLS at its route)'
Write-Host '  UI:  http://localhost:11200/pub/pit-claim/'
Write-Host ''
Write-Host 'Logs: .\local-dev\start-local.ps1 -Logs    Stop: .\local-dev\start-local.ps1 -Down'
