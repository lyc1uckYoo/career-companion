param(
    [int]$BackendPort = 0,
    [int]$FrontendPort = 0
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

. (Join-Path $PSScriptRoot 'runtime-common.ps1')

$repositoryRoot = Get-CareerRepositoryRoot
$paths = Get-CareerRuntimePaths -RepositoryRoot $repositoryRoot

if (-not (Test-Path -LiteralPath $paths.StateFile -PathType Leaf)) {
    Write-Output 'BACKEND_PROCESS=DOWN'
    Write-Output 'BACKEND_HTTP=DOWN'
    Write-Output 'FRONTEND_PROCESS=DOWN'
    Write-Output 'FRONTEND_HTTP=DOWN'
    Write-Output 'LOCAL_STATUS=DOWN'
    exit 1
}

try {
    $state = Get-Content -LiteralPath $paths.StateFile -Raw -Encoding utf8 | ConvertFrom-Json
}
catch {
    Write-Error "Runtime state is unreadable: $($paths.StateFile)"
    exit 1
}

if ([System.IO.Path]::GetFullPath([string]$state.repositoryRoot) -ne $repositoryRoot) {
    Write-Error 'Runtime state belongs to a different repository root'
    exit 1
}

$resolvedBackendPort = if ($BackendPort -gt 0) {
    Resolve-CareerPort -ParameterValue $BackendPort -EnvironmentName 'CAREERCOMPANION_BACKEND_PORT' -DefaultValue 8080
}
else {
    [int]$state.backend.port
}

$resolvedFrontendPort = if ($FrontendPort -gt 0) {
    Resolve-CareerPort -ParameterValue $FrontendPort -EnvironmentName 'CAREERCOMPANION_FRONTEND_PORT' -DefaultValue 5173
}
else {
    [int]$state.frontend.port
}

$backendProcessUp = Test-CareerProcessRecord -Record $state.backend
$frontendProcessUp = Test-CareerProcessRecord -Record $state.frontend
$backendHttpUp = $false
$frontendHttpUp = $false

if ($backendProcessUp) {
    try {
        $backendResponse = Invoke-WebRequest -Uri "http://127.0.0.1:$resolvedBackendPort/api/health" -UseBasicParsing -TimeoutSec 3
        $backendBody = $backendResponse.Content | ConvertFrom-Json
        $backendHttpUp = $backendResponse.StatusCode -eq 200 `
            -and $backendBody.status -eq 'UP' `
            -and $backendBody.application -eq 'career-companion'
    }
    catch {
        $backendHttpUp = $false
    }
}

if ($frontendProcessUp) {
    $frontendHttpUp = Test-CareerHttp -Uri "http://127.0.0.1:$resolvedFrontendPort/" -TimeoutSeconds 3
}

Write-Output "BACKEND_PROCESS=$(if ($backendProcessUp) { 'UP' } else { 'DOWN' })"
Write-Output "BACKEND_HTTP=$(if ($backendHttpUp) { 'UP' } else { 'DOWN' })"
Write-Output "FRONTEND_PROCESS=$(if ($frontendProcessUp) { 'UP' } else { 'DOWN' })"
Write-Output "FRONTEND_HTTP=$(if ($frontendHttpUp) { 'UP' } else { 'DOWN' })"

if ($backendProcessUp -and $backendHttpUp -and $frontendProcessUp -and $frontendHttpUp) {
    Write-Output 'LOCAL_STATUS=UP'
    exit 0
}

Write-Output 'LOCAL_STATUS=DOWN'
exit 1
