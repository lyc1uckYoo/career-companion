param()

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

. (Join-Path $PSScriptRoot 'runtime-common.ps1')

$repositoryRoot = Get-CareerRepositoryRoot
$paths = Get-CareerRuntimePaths -RepositoryRoot $repositoryRoot

if (-not (Test-Path -LiteralPath $paths.StateFile -PathType Leaf)) {
    Write-Output 'LOCAL_STOP=ALREADY_STOPPED'
    exit 0
}

try {
    $state = Get-Content -LiteralPath $paths.StateFile -Raw -Encoding utf8 | ConvertFrom-Json
}
catch {
    Write-Error "Runtime state is unreadable; refusing to terminate any process: $($paths.StateFile)"
    exit 1
}

if ([System.IO.Path]::GetFullPath([string]$state.repositoryRoot) -ne $repositoryRoot) {
    Write-Error 'Runtime state belongs to a different repository root; refusing to terminate any process'
    exit 1
}

Stop-CareerRecordedProcess -Record $state.frontend -Name 'Frontend'
Stop-CareerRecordedProcess -Record $state.backend -Name 'Backend'

$deadline = [DateTime]::UtcNow.AddSeconds(10)
do {
    $backendListening = Test-CareerPortListening -Port ([int]$state.backend.port)
    $frontendListening = Test-CareerPortListening -Port ([int]$state.frontend.port)
    if (-not $backendListening -and -not $frontendListening) {
        break
    }
    Start-Sleep -Milliseconds 250
}
while ([DateTime]::UtcNow -lt $deadline)

Assert-CareerPathWithinRepository -Path $paths.StateFile -RepositoryRoot $repositoryRoot
Remove-Item -LiteralPath $paths.StateFile -Force

if ($backendListening -or $frontendListening) {
    Write-Error 'Recorded processes stopped, but one or more recorded ports remain occupied; no unknown process was terminated'
    exit 1
}

Write-Output 'LOCAL_STOP=STOPPED'
exit 0
