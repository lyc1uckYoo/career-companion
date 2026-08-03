Set-StrictMode -Version Latest

function Get-CareerRepositoryRoot {
    return [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
}

function Get-CareerRuntimePaths {
    param(
        [Parameter(Mandatory = $true)]
        [string]$RepositoryRoot
    )

    return [pscustomobject]@{
        StateDirectory = Join-Path $RepositoryRoot 'data\runtime'
        StateFile = Join-Path $RepositoryRoot 'data\runtime\local-processes.json'
        LogDirectory = Join-Path $RepositoryRoot 'logs\local'
        BackendJar = Join-Path $RepositoryRoot 'backend\app\target\career-companion-app-0.1.0-SNAPSHOT.jar'
        BackendPom = Join-Path $RepositoryRoot 'backend\pom.xml'
        FrontendDirectory = Join-Path $RepositoryRoot 'frontend'
        FrontendVite = Join-Path $RepositoryRoot 'frontend\node_modules\vite\bin\vite.js'
    }
}

function Resolve-CareerPort {
    param(
        [int]$ParameterValue,
        [Parameter(Mandatory = $true)]
        [string]$EnvironmentName,
        [Parameter(Mandatory = $true)]
        [int]$DefaultValue
    )

    if ($ParameterValue -gt 0) {
        $port = $ParameterValue
    }
    else {
        $environmentValue = [System.Environment]::GetEnvironmentVariable($EnvironmentName)
        if ([string]::IsNullOrWhiteSpace($environmentValue)) {
            $port = $DefaultValue
        }
        else {
            $parsedPort = 0
            if (-not [int]::TryParse($environmentValue, [ref]$parsedPort)) {
                throw "$EnvironmentName must be an integer port"
            }
            $port = $parsedPort
        }
    }

    if ($port -lt 1 -or $port -gt 65535) {
        throw "$EnvironmentName must be between 1 and 65535"
    }

    return $port
}

function Test-CareerPortListening {
    param(
        [Parameter(Mandatory = $true)]
        [int]$Port
    )

    return $null -ne (Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Test-CareerProcessRecord {
    param(
        [Parameter(Mandatory = $true)]
        [psobject]$Record
    )

    if ($null -eq $Record.pid -or $null -eq $Record.startedAtUtc) {
        return $false
    }

    $process = Get-Process -Id ([int]$Record.pid) -ErrorAction SilentlyContinue
    if ($null -eq $process) {
        return $false
    }

    try {
        $expectedStart = [DateTime]::Parse(
            [string]$Record.startedAtUtc,
            [System.Globalization.CultureInfo]::InvariantCulture,
            [System.Globalization.DateTimeStyles]::RoundtripKind
        ).ToUniversalTime()
        $actualStart = $process.StartTime.ToUniversalTime()
        return [Math]::Abs(($actualStart - $expectedStart).TotalSeconds) -lt 1
    }
    catch {
        return $false
    }
}

function Test-CareerHttp {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Uri,
        [int]$TimeoutSeconds = 2
    )

    try {
        $response = Invoke-WebRequest -Uri $Uri -UseBasicParsing -TimeoutSec $TimeoutSeconds
        return $response.StatusCode -ge 200 -and $response.StatusCode -lt 300
    }
    catch {
        return $false
    }
}

function Wait-CareerHttp {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Uri,
        [int]$TimeoutSeconds = 30
    )

    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    while ([DateTime]::UtcNow -lt $deadline) {
        if (Test-CareerHttp -Uri $Uri) {
            return $true
        }
        Start-Sleep -Milliseconds 300
    }

    return $false
}

function Assert-CareerPathWithinRepository {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Path,
        [Parameter(Mandatory = $true)]
        [string]$RepositoryRoot
    )

    $resolvedRoot = [System.IO.Path]::GetFullPath($RepositoryRoot).TrimEnd('\') + '\'
    $resolvedPath = [System.IO.Path]::GetFullPath($Path)
    if (-not $resolvedPath.StartsWith($resolvedRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Path is outside the repository: $resolvedPath"
    }
}

function Stop-CareerRecordedProcess {
    param(
        [Parameter(Mandatory = $true)]
        [psobject]$Record,
        [Parameter(Mandatory = $true)]
        [string]$Name
    )

    if (-not (Test-CareerProcessRecord -Record $Record)) {
        Write-Output "$Name process is not running with the recorded identity; skip termination"
        return
    }

    $processId = [int]$Record.pid
    & taskkill.exe /PID $processId /T /F | Out-Null
    if ($LASTEXITCODE -ne 0 -and $null -ne (Get-Process -Id $processId -ErrorAction SilentlyContinue)) {
        throw "Failed to stop $Name process tree (PID $processId)"
    }

    Write-Output "$Name process tree stopped (PID $processId)"
}

function Stop-CareerStartedProcess {
    param(
        [System.Diagnostics.Process]$Process,
        [Parameter(Mandatory = $true)]
        [string]$Name
    )

    if ($null -eq $Process) {
        return
    }

    $Process.Refresh()
    if ($Process.HasExited) {
        return
    }

    $processId = $Process.Id
    & taskkill.exe /PID $processId /T /F | Out-Null
    if ($LASTEXITCODE -ne 0 -and $null -ne (Get-Process -Id $processId -ErrorAction SilentlyContinue)) {
        throw "Failed to clean up newly started $Name process tree (PID $processId)"
    }
}
