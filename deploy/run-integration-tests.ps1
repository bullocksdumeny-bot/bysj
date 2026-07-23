param([switch]$StartDatabase,[switch]$StopAfter)
$ErrorActionPreference='Stop'
$compose=Join-Path $PSScriptRoot ($(if($StartDatabase){'compose.integration.yml'}else{'compose.yml'}))
if($StartDatabase){
  if(-not(Get-Command docker -ErrorAction SilentlyContinue)){throw 'Docker is required.'}
  if([string]::IsNullOrWhiteSpace($env:IT_DB_PASSWORD)){$env:IT_DB_PASSWORD=[guid]::NewGuid().ToString('N')}
  if([string]::IsNullOrWhiteSpace($env:IT_MYSQL_ROOT_PASSWORD)){$env:IT_MYSQL_ROOT_PASSWORD=[guid]::NewGuid().ToString('N')}
  $env:COMPOSE_PROJECT_NAME='campus-workflow-it'
  docker compose -f $compose down -v --remove-orphans
  docker compose -f $compose up -d --wait mysql
  if($LASTEXITCODE-ne 0){throw 'Could not start isolated MySQL.'}
  $env:TEST_DB_URL='jdbc:mysql://127.0.0.1:13306/campus_workflow_it?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false';$env:TEST_DB_USERNAME='campus_it';$env:TEST_DB_PASSWORD=$env:IT_DB_PASSWORD;$env:TEST_MYSQL_ADMIN_URL='jdbc:mysql://127.0.0.1:13306/';$env:TEST_MYSQL_ADMIN_USERNAME='root';$env:TEST_MYSQL_ADMIN_PASSWORD=$env:IT_MYSQL_ROOT_PASSWORD
}
foreach($name in @('TEST_DB_URL','TEST_DB_USERNAME','TEST_DB_PASSWORD','TEST_MYSQL_ADMIN_URL','TEST_MYSQL_ADMIN_USERNAME','TEST_MYSQL_ADMIN_PASSWORD')){if([string]::IsNullOrWhiteSpace((Get-Item "Env:$name" -ErrorAction SilentlyContinue).Value)){throw "Missing required integration-test environment variable: $name"}}
$env:RUN_EXTERNAL_INTEGRATION='true';$env:SPRING_PROFILES_ACTIVE='test,demo';if([string]::IsNullOrWhiteSpace($env:DEMO_PASSWORD)){$env:DEMO_PASSWORD=[guid]::NewGuid().ToString('N')}
Push-Location (Join-Path $PSScriptRoot '..\backend');try{mvn -B -Pintegration test;if($LASTEXITCODE-ne 0){throw 'Integration tests failed.'}}finally{Pop-Location}
if($StopAfter){docker compose -f $compose down}
Write-Host 'Integration reports: backend/target/surefire-reports'
