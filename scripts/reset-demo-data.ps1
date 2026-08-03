param(
    [string]$MySqlHost = '127.0.0.1',
    [int]$MySqlPort = 3306,
    [string]$DatabaseName = 'career_companion_unified',
    [switch]$AllowIsolatedTestDatabase,
    [string]$MySqlExecutable = 'mysql.exe'
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Get-RequiredEnvironmentValue {
    param([Parameter(Mandatory = $true)][string]$Name)

    $value = [System.Environment]::GetEnvironmentVariable($Name)
    if ([string]::IsNullOrWhiteSpace($value)) {
        throw "$Name must be set in the current process environment"
    }
    return $value
}

$normalizedDatabaseName = $DatabaseName.Trim()
$isPersistentDatabase = $normalizedDatabaseName.Equals(
    'career_companion_unified',
    [System.StringComparison]::OrdinalIgnoreCase
)
$isAllowedTestDatabase =
    $AllowIsolatedTestDatabase.IsPresent `
    -and $normalizedDatabaseName -cmatch '^cc_task[0-9]{4}[a-z]?_it$'

if (-not $isPersistentDatabase -and -not $isAllowedTestDatabase) {
    throw "DatabaseName is not allowed for demo reset: $normalizedDatabaseName"
}
if ($isPersistentDatabase) {
    $normalizedDatabaseName = 'career_companion_unified'
}
if ($MySqlPort -lt 1 -or $MySqlPort -gt 65535) {
    throw 'MySqlPort must be between 1 and 65535'
}

$applicationUsername = Get-RequiredEnvironmentValue -Name 'CAREERCOMPANION_DB_USERNAME'
$applicationPassword = Get-RequiredEnvironmentValue -Name 'CAREERCOMPANION_DB_PASSWORD'
$mysqlCommand = Get-Command $MySqlExecutable -ErrorAction Stop
$repositoryRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$demoDirectory = Join-Path $repositoryRoot 'database\demo'
$demoScripts = @(
    'R__identity_demo_data.sql',
    'R__applicant_profile_demo_data.sql',
    'R__applicant_resume_demo_data.sql',
    'R__enterprise_review_demo_data.sql',
    'R__job_position_demo_data.sql',
    'R__application_demo_data.sql',
    'R__interview_notification_demo_data.sql',
    'R__public_portal_demo_data.sql',
    'R__account_auxiliary_demo_data.sql'
)

$previousMySqlPassword = [System.Environment]::GetEnvironmentVariable('MYSQL_PWD')
try {
    [System.Environment]::SetEnvironmentVariable('MYSQL_PWD', $applicationPassword)

    $migrationStatus = @(& $mysqlCommand.Source `
        --default-character-set=utf8mb4 `
        --host=$MySqlHost `
        --port=$MySqlPort `
        --user=$applicationUsername `
        --database=$normalizedDatabaseName `
        --batch `
        --skip-column-names `
        --execute="SELECT CONCAT(version, ':', success) FROM flyway_schema_history WHERE type = 'SQL' ORDER BY installed_rank;" 2>&1)
    $expectedMigrationStatus = @(
        '001:1', '002:1', '003:1', '004:1', '005:1',
        '006:1', '007:1', '008:1', '009:1', '010:1'
    )
    if (
        $LASTEXITCODE -ne 0 `
        -or $migrationStatus.Count -ne $expectedMigrationStatus.Count `
        -or (Compare-Object -ReferenceObject $expectedMigrationStatus `
            -DifferenceObject $migrationStatus -SyncWindow 0)
    ) {
        throw 'Target database must have successful Flyway migrations V001 through V010 before demo reset'
    }

    foreach ($scriptName in $demoScripts) {
        $scriptPath = Join-Path $demoDirectory $scriptName
        if (-not (Test-Path -LiteralPath $scriptPath -PathType Leaf)) {
            throw "Demo script not found: $scriptPath"
        }
        $mysqlSourcePath = $scriptPath.Replace('\', '/')
        Write-Output "Applying demo fixture: $scriptName"
        $scriptOutput = & $mysqlCommand.Source `
            --default-character-set=utf8mb4 `
            --host=$MySqlHost `
            --port=$MySqlPort `
            --user=$applicationUsername `
            --database=$normalizedDatabaseName `
            --batch `
            --execute="source $mysqlSourcePath" 2>&1
        if ($LASTEXITCODE -ne 0) {
            throw "Demo fixture failed ($scriptName): $($scriptOutput -join [Environment]::NewLine)"
        }
    }
}
finally {
    [System.Environment]::SetEnvironmentVariable('MYSQL_PWD', $previousMySqlPassword)
}

Write-Output "DEMO_DATA_RESET=$normalizedDatabaseName"
