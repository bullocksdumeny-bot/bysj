$ErrorActionPreference = 'Stop'

foreach ($name in @('TEST_DB_URL', 'TEST_DB_USERNAME', 'TEST_DB_PASSWORD', 'TEST_MYSQL_ADMIN_URL', 'TEST_MYSQL_ADMIN_USERNAME', 'TEST_MYSQL_ADMIN_PASSWORD')) {
    if ([string]::IsNullOrWhiteSpace((Get-Item "Env:$name" -ErrorAction SilentlyContinue).Value)) {
        throw "Missing required integration-test environment variable: $name"
    }
}

$env:RUN_EXTERNAL_INTEGRATION = 'true'
$env:COMPOSE_PROJECT_NAME = if ([string]::IsNullOrWhiteSpace($env:COMPOSE_PROJECT_NAME)) { 'campus-workflow-integration' } else { $env:COMPOSE_PROJECT_NAME }
$compose = Join-Path $PSScriptRoot 'compose.yml'
docker compose -f $compose up -d --wait mysql redis
if ($LASTEXITCODE -ne 0) { throw 'Could not start MySQL and Redis for integration tests.' }

Push-Location (Join-Path $PSScriptRoot '..\backend')
try {
    mvn -B -Pintegration test
    if ($LASTEXITCODE -ne 0) { throw 'Integration tests failed.' }
} finally {
    Pop-Location
}

Write-Host 'Integration reports: backend/target/surefire-reports'
