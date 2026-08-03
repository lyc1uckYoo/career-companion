param(
    [int]$BackendPort = 0,
    [int]$FrontendPort = 0
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

. (Join-Path $PSScriptRoot 'runtime-common.ps1')

$repositoryRoot = Get-CareerRepositoryRoot
$paths = Get-CareerRuntimePaths -RepositoryRoot $repositoryRoot
$resolvedBackendPort = Resolve-CareerPort -ParameterValue $BackendPort -EnvironmentName 'CAREERCOMPANION_BACKEND_PORT' -DefaultValue 8080
$resolvedFrontendPort = Resolve-CareerPort -ParameterValue $FrontendPort -EnvironmentName 'CAREERCOMPANION_FRONTEND_PORT' -DefaultValue 5173

if ($resolvedBackendPort -eq $resolvedFrontendPort) {
    throw 'Backend and frontend ports must be different'
}

if (Test-Path -LiteralPath $paths.StateFile -PathType Leaf) {
    try {
        $existingState = Get-Content -LiteralPath $paths.StateFile -Raw -Encoding utf8 | ConvertFrom-Json
    }
    catch {
        throw "Runtime state is unreadable; inspect or remove it explicitly: $($paths.StateFile)"
    }

    if ([System.IO.Path]::GetFullPath([string]$existingState.repositoryRoot) -ne $repositoryRoot) {
        throw 'Runtime state belongs to a different repository root'
    }

    $backendRecorded = Test-CareerProcessRecord -Record $existingState.backend
    $frontendRecorded = Test-CareerProcessRecord -Record $existingState.frontend
    if ($backendRecorded -and $frontendRecorded) {
        if ([int]$existingState.backend.port -ne $resolvedBackendPort `
            -or [int]$existingState.frontend.port -ne $resolvedFrontendPort) {
            throw 'Project is already running with different ports; stop it before changing port configuration'
        }

        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'check-local.ps1')
        if ($LASTEXITCODE -eq 0) {
            Write-Output 'LOCAL_START=ALREADY_RUNNING'
            exit 0
        }
        throw 'Recorded project processes are running but unhealthy; run stop-local.ps1 before retrying'
    }

    if ($backendRecorded -or $frontendRecorded) {
        throw 'Only part of the recorded runtime is still active; run stop-local.ps1 before retrying'
    }

    Assert-CareerPathWithinRepository -Path $paths.StateFile -RepositoryRoot $repositoryRoot
    Remove-Item -LiteralPath $paths.StateFile -Force
}

foreach ($port in @($resolvedBackendPort, $resolvedFrontendPort)) {
    if (Test-CareerPortListening -Port $port) {
        throw "Port $port is already occupied; no process was terminated"
    }
}

New-Item -ItemType Directory -Path $paths.StateDirectory -Force | Out-Null
New-Item -ItemType Directory -Path $paths.LogDirectory -Force | Out-Null

Write-Output 'Building backend...'
& (Join-Path $repositoryRoot 'mvnw.cmd') -q -f $paths.BackendPom package -DskipTests
if ($LASTEXITCODE -ne 0) {
    throw "Backend build failed with exit code $LASTEXITCODE"
}

if (-not (Test-Path -LiteralPath $paths.BackendJar -PathType Leaf)) {
    throw "Backend artifact was not generated: $($paths.BackendJar)"
}

if (-not (Test-Path -LiteralPath (Join-Path $paths.FrontendDirectory 'node_modules') -PathType Container)) {
    Write-Output 'Installing frontend dependencies...'
    Push-Location $paths.FrontendDirectory
    try {
        & npm.cmd ci
        if ($LASTEXITCODE -ne 0) {
            throw "Frontend dependency installation failed with exit code $LASTEXITCODE"
        }
    }
    finally {
        Pop-Location
    }
}

if (-not (Test-Path -LiteralPath $paths.FrontendVite -PathType Leaf)) {
    throw "Vite executable was not found: $($paths.FrontendVite)"
}

$timestamp = [DateTime]::Now.ToString('yyyyMMdd-HHmmss')
$backendStdout = Join-Path $paths.LogDirectory "backend-$timestamp.out.log"
$backendStderr = Join-Path $paths.LogDirectory "backend-$timestamp.err.log"
$frontendStdout = Join-Path $paths.LogDirectory "frontend-$timestamp.out.log"
$frontendStderr = Join-Path $paths.LogDirectory "frontend-$timestamp.err.log"
$backendProcess = $null
$frontendProcess = $null

try {
    $previousServerPort = [System.Environment]::GetEnvironmentVariable('SERVER_PORT')
    [System.Environment]::SetEnvironmentVariable('SERVER_PORT', [string]$resolvedBackendPort)
    try {
        $backendProcess = Start-Process `
            -FilePath 'java.exe' `
            -ArgumentList @('-jar', "`"$($paths.BackendJar)`"") `
            -WorkingDirectory $repositoryRoot `
            -RedirectStandardOutput $backendStdout `
            -RedirectStandardError $backendStderr `
            -PassThru `
            -WindowStyle Hidden
    }
    finally {
        [System.Environment]::SetEnvironmentVariable('SERVER_PORT', $previousServerPort)
    }

    $previousProxyTarget = [System.Environment]::GetEnvironmentVariable('VITE_API_PROXY_TARGET')
    [System.Environment]::SetEnvironmentVariable(
        'VITE_API_PROXY_TARGET',
        "http://127.0.0.1:$resolvedBackendPort"
    )
    try {
        $frontendProcess = Start-Process `
            -FilePath 'node.exe' `
            -ArgumentList @(
                "`"$($paths.FrontendVite)`"",
                '--host',
                '127.0.0.1',
                '--port',
                [string]$resolvedFrontendPort,
                '--strictPort'
            ) `
            -WorkingDirectory $paths.FrontendDirectory `
            -RedirectStandardOutput $frontendStdout `
            -RedirectStandardError $frontendStderr `
            -PassThru `
            -WindowStyle Hidden
    }
    finally {
        [System.Environment]::SetEnvironmentVariable('VITE_API_PROXY_TARGET', $previousProxyTarget)
    }

    $backendProcess.Refresh()
    $frontendProcess.Refresh()
    $state = [ordered]@{
        repositoryRoot = $repositoryRoot
        createdAtUtc = [DateTime]::UtcNow.ToString('o')
        backend = [ordered]@{
            pid = $backendProcess.Id
            startedAtUtc = $backendProcess.StartTime.ToUniversalTime().ToString('o')
            port = $resolvedBackendPort
            stdout = $backendStdout
            stderr = $backendStderr
        }
        frontend = [ordered]@{
            pid = $frontendProcess.Id
            startedAtUtc = $frontendProcess.StartTime.ToUniversalTime().ToString('o')
            port = $resolvedFrontendPort
            stdout = $frontendStdout
            stderr = $frontendStderr
        }
    }

    $temporaryStateFile = "$($paths.StateFile).tmp"
    Assert-CareerPathWithinRepository -Path $temporaryStateFile -RepositoryRoot $repositoryRoot
    $state | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $temporaryStateFile -Encoding utf8
    Move-Item -LiteralPath $temporaryStateFile -Destination $paths.StateFile -Force

    if (-not (Wait-CareerHttp -Uri "http://127.0.0.1:$resolvedBackendPort/api/health" -TimeoutSeconds 30)) {
        throw "Backend did not become healthy; inspect $backendStderr"
    }
    if (-not (Wait-CareerHttp -Uri "http://127.0.0.1:$resolvedFrontendPort/" -TimeoutSeconds 30)) {
        throw "Frontend did not become healthy; inspect $frontendStderr"
    }

    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'check-local.ps1')
    if ($LASTEXITCODE -ne 0) {
        throw 'Local health check failed after startup'
    }

    Write-Output "LOCAL_START=STARTED"
    Write-Output "FRONTEND_URL=http://127.0.0.1:$resolvedFrontendPort/"
    Write-Output "BACKEND_HEALTH=http://127.0.0.1:$resolvedBackendPort/api/health"
}
catch {
    if (Test-Path -LiteralPath $paths.StateFile -PathType Leaf) {
        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'stop-local.ps1') | Out-Host
    }
    else {
        Stop-CareerStartedProcess -Process $frontendProcess -Name 'frontend'
        Stop-CareerStartedProcess -Process $backendProcess -Name 'backend'
    }
    throw
}
