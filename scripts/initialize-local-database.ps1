param(
    [string]$MySqlHost = '127.0.0.1',
    [int]$MySqlPort = 3306,
    [string]$DatabaseName = 'career_companion_unified',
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

function ConvertTo-MySqlStringLiteral {
    param([Parameter(Mandatory = $true)][string]$Value)

    if ($Value.Contains("`0") -or $Value.Contains("`r") -or $Value.Contains("`n")) {
        throw 'MySQL password contains an unsupported control character'
    }
    $escaped = $Value.Replace('\', '\\').Replace("'", "\'")
    return "'$escaped'"
}

$normalizedDatabaseName = $DatabaseName.Trim()
if (-not $normalizedDatabaseName.Equals(
    'career_companion_unified',
    [System.StringComparison]::OrdinalIgnoreCase
)) {
    throw "DatabaseName is not allowed for persistent initialization: $normalizedDatabaseName"
}
$normalizedDatabaseName = 'career_companion_unified'

if ($MySqlPort -lt 1 -or $MySqlPort -gt 65535) {
    throw 'MySqlPort must be between 1 and 65535'
}

$adminUsername = Get-RequiredEnvironmentValue -Name 'CAREERCOMPANION_DB_ADMIN_USERNAME'
$adminPassword = Get-RequiredEnvironmentValue -Name 'CAREERCOMPANION_DB_ADMIN_PASSWORD'
$applicationUsername = Get-RequiredEnvironmentValue -Name 'CAREERCOMPANION_DB_USERNAME'
$applicationPassword = Get-RequiredEnvironmentValue -Name 'CAREERCOMPANION_DB_PASSWORD'

$usernamePattern = '^[A-Za-z0-9_]+$'
if ($adminUsername -notmatch $usernamePattern -or $applicationUsername -notmatch $usernamePattern) {
    throw 'MySQL usernames may only contain letters, digits, and underscores'
}
if ($applicationUsername.Equals('root', [System.StringComparison]::OrdinalIgnoreCase)) {
    throw 'CAREERCOMPANION_DB_USERNAME must not be root'
}
if ($applicationUsername.Equals($adminUsername, [System.StringComparison]::OrdinalIgnoreCase)) {
    throw 'Bootstrap and application MySQL usernames must be different'
}
if ($applicationPassword -notmatch '^[A-Za-z0-9!@#$%^&*._+\-]{4,128}$') {
    throw 'CAREERCOMPANION_DB_PASSWORD must be 4-128 safe ASCII characters'
}

$mysqlCommand = Get-Command $MySqlExecutable -ErrorAction Stop
$repositoryRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$mavenWrapper = Join-Path $repositoryRoot 'mvnw.cmd'
$backendPom = Join-Path $repositoryRoot 'backend\pom.xml'
$backendJar = Join-Path $repositoryRoot 'backend\app\target\career-companion-app-0.1.0-SNAPSHOT.jar'

$applicationPasswordLiteral = ConvertTo-MySqlStringLiteral -Value $applicationPassword
$bootstrapSql = @"
CREATE DATABASE IF NOT EXISTS career_companion_unified
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$applicationUsername'@'localhost'
  IDENTIFIED BY $applicationPasswordLiteral;
ALTER USER '$applicationUsername'@'localhost'
  IDENTIFIED BY $applicationPasswordLiteral;
CREATE USER IF NOT EXISTS '$applicationUsername'@'127.0.0.1'
  IDENTIFIED BY $applicationPasswordLiteral;
ALTER USER '$applicationUsername'@'127.0.0.1'
  IDENTIFIED BY $applicationPasswordLiteral;
GRANT ALL PRIVILEGES ON career_companion_unified.* TO '$applicationUsername'@'localhost';
GRANT ALL PRIVILEGES ON career_companion_unified.* TO '$applicationUsername'@'127.0.0.1';
"@

$previousMySqlPassword = [System.Environment]::GetEnvironmentVariable('MYSQL_PWD')
try {
    [System.Environment]::SetEnvironmentVariable('MYSQL_PWD', $adminPassword)
    $mysqlStateBefore = @(& $mysqlCommand.Source `
        --host=$MySqlHost `
        --port=$MySqlPort `
        --user=$adminUsername `
        --batch `
        --skip-column-names `
        --execute="SELECT @@GLOBAL.log_bin, @@GLOBAL.log_bin_trust_function_creators;" 2>&1)
    if ($LASTEXITCODE -ne 0 -or $mysqlStateBefore.Count -ne 1) {
        throw "Unable to inspect MySQL binary-log state: $($mysqlStateBefore -join [Environment]::NewLine)"
    }
    $mysqlStateValues = $mysqlStateBefore[0] -split "`t"
    if ($mysqlStateValues.Count -ne 2) {
        throw 'MySQL binary-log state returned an unexpected shape'
    }
    $logBinEnabled = $mysqlStateValues[0] -eq '1'
    $trustFunctionCreatorsBefore = $mysqlStateValues[1] -eq '1'
    Write-Output "MYSQL_LOG_BIN=$([int]$logBinEnabled)"
    Write-Output "MYSQL_TRUST_FUNCTION_CREATORS_BEFORE=$([int]$trustFunctionCreatorsBefore)"

    if ($logBinEnabled -and -not $trustFunctionCreatorsBefore) {
        & $mysqlCommand.Source `
            --host=$MySqlHost `
            --port=$MySqlPort `
            --user=$adminUsername `
            --execute='SET PERSIST log_bin_trust_function_creators=ON;' 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) {
            throw 'Unable to persist log_bin_trust_function_creators=ON'
        }
    }

    $trustFunctionCreatorsAfter = @(& $mysqlCommand.Source `
        --host=$MySqlHost `
        --port=$MySqlPort `
        --user=$adminUsername `
        --batch `
        --skip-column-names `
        --execute="SELECT @@GLOBAL.log_bin_trust_function_creators;" 2>&1)
    if ($LASTEXITCODE -ne 0 -or $trustFunctionCreatorsAfter.Count -ne 1) {
        throw 'Unable to verify log_bin_trust_function_creators'
    }
    Write-Output "MYSQL_TRUST_FUNCTION_CREATORS_AFTER=$($trustFunctionCreatorsAfter[0])"

    $bootstrapOutput = $bootstrapSql | & $mysqlCommand.Source `
        --default-character-set=utf8mb4 `
        --host=$MySqlHost `
        --port=$MySqlPort `
        --user=$adminUsername `
        --batch `
        --skip-column-names 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "MySQL bootstrap failed: $($bootstrapOutput -join [Environment]::NewLine)"
    }
}
finally {
    [System.Environment]::SetEnvironmentVariable('MYSQL_PWD', $previousMySqlPassword)
}

$previousAdminUsernameEnvironment =
    [System.Environment]::GetEnvironmentVariable('CAREERCOMPANION_DB_ADMIN_USERNAME')
$previousAdminPasswordEnvironment =
    [System.Environment]::GetEnvironmentVariable('CAREERCOMPANION_DB_ADMIN_PASSWORD')
$previousApplicationUsernameEnvironment =
    [System.Environment]::GetEnvironmentVariable('CAREERCOMPANION_DB_USERNAME')
$previousApplicationPasswordEnvironment =
    [System.Environment]::GetEnvironmentVariable('CAREERCOMPANION_DB_PASSWORD')
[System.Environment]::SetEnvironmentVariable('CAREERCOMPANION_DB_ADMIN_USERNAME', $null)
[System.Environment]::SetEnvironmentVariable('CAREERCOMPANION_DB_ADMIN_PASSWORD', $null)
[System.Environment]::SetEnvironmentVariable('CAREERCOMPANION_DB_USERNAME', $null)
[System.Environment]::SetEnvironmentVariable('CAREERCOMPANION_DB_PASSWORD', $null)

try {
    if (
        $null -ne [System.Environment]::GetEnvironmentVariable(
            'CAREERCOMPANION_DB_ADMIN_USERNAME'
        ) `
        -or $null -ne [System.Environment]::GetEnvironmentVariable(
            'CAREERCOMPANION_DB_ADMIN_PASSWORD'
        )
    ) {
        throw 'Bootstrap credentials must be cleared before starting child processes'
    }

    Write-Output 'Building backend migration artifact...'
    & $mavenWrapper -q -f $backendPom package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        throw "Backend build failed with exit code $LASTEXITCODE"
    }
    if (-not (Test-Path -LiteralPath $backendJar -PathType Leaf)) {
        throw "Backend artifact was not generated: $backendJar"
    }

    $runtimeEnvironment = [ordered]@{
        SPRING_PROFILES_ACTIVE = 'identity'
        CAREERCOMPANION_DB_URL = "jdbc:mysql://${MySqlHost}:${MySqlPort}/${normalizedDatabaseName}?serverTimezone=Asia/Shanghai&useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true"
        CAREERCOMPANION_DB_USERNAME = $applicationUsername
        CAREERCOMPANION_DB_PASSWORD = $applicationPassword
        CAREERCOMPANION_JWT_SECRET = [System.Environment]::GetEnvironmentVariable('CAREERCOMPANION_JWT_SECRET')
    }
    if ([string]::IsNullOrWhiteSpace($runtimeEnvironment.CAREERCOMPANION_JWT_SECRET)) {
        $randomBytes = New-Object byte[] 48
        $randomGenerator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            $randomGenerator.GetBytes($randomBytes)
        }
        finally {
            $randomGenerator.Dispose()
        }
        $runtimeEnvironment.CAREERCOMPANION_JWT_SECRET = [Convert]::ToBase64String($randomBytes)
    }

    $previousRuntimeEnvironment = @{}
    try {
        foreach ($entry in $runtimeEnvironment.GetEnumerator()) {
            $previousRuntimeEnvironment[$entry.Key] =
                [System.Environment]::GetEnvironmentVariable($entry.Key)
            [System.Environment]::SetEnvironmentVariable($entry.Key, [string]$entry.Value)
        }

        & java.exe -jar $backendJar `
            '--spring.main.web-application-type=none' `
            '--spring.main.banner-mode=off'
        if ($LASTEXITCODE -ne 0) {
            throw "Flyway application bootstrap failed with exit code $LASTEXITCODE"
        }
    }
    finally {
        foreach ($entry in $previousRuntimeEnvironment.GetEnumerator()) {
            [System.Environment]::SetEnvironmentVariable($entry.Key, $entry.Value)
        }
    }

    try {
        [System.Environment]::SetEnvironmentVariable('MYSQL_PWD', $applicationPassword)
        $flywayVersion = & $mysqlCommand.Source `
            --default-character-set=utf8mb4 `
            --host=$MySqlHost `
            --port=$MySqlPort `
            --user=$applicationUsername `
            --database=$normalizedDatabaseName `
            --batch `
            --skip-column-names `
            --execute="SELECT CONCAT(version, ':', success) FROM flyway_schema_history WHERE type = 'SQL' ORDER BY installed_rank;" 2>&1
        if ($LASTEXITCODE -ne 0) {
            throw "Flyway history verification failed: $($flywayVersion -join [Environment]::NewLine)"
        }
    }
    finally {
        [System.Environment]::SetEnvironmentVariable('MYSQL_PWD', $previousMySqlPassword)
    }

    Write-Output 'LOCAL_DATABASE_INITIALIZED=career_companion_unified'
    Write-Output "FLYWAY_HISTORY=$($flywayVersion -join ',')"
}
finally {
    [System.Environment]::SetEnvironmentVariable(
        'CAREERCOMPANION_DB_ADMIN_USERNAME',
        $previousAdminUsernameEnvironment
    )
    [System.Environment]::SetEnvironmentVariable(
        'CAREERCOMPANION_DB_ADMIN_PASSWORD',
        $previousAdminPasswordEnvironment
    )
    [System.Environment]::SetEnvironmentVariable(
        'CAREERCOMPANION_DB_USERNAME',
        $previousApplicationUsernameEnvironment
    )
    [System.Environment]::SetEnvironmentVariable(
        'CAREERCOMPANION_DB_PASSWORD',
        $previousApplicationPasswordEnvironment
    )
}
