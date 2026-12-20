# Run in a fresh pwsh process after mvn verify and npm ci.
param([string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin', [switch]$IntegrationOnly)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path $PSScriptRoot
$work = Join-Path $root "backend/target/check-$([guid]::NewGuid())"
New-Item -ItemType Directory $work | Out-Null
if ($IsLinux -and !$PSBoundParameters.ContainsKey('PgBin')) { $PgBin=pg_config --bindir }
$env:PATH = $PgBin + [IO.Path]::PathSeparator + $env:PATH
$npm = $IsWindows ? 'npm.cmd' : 'npm'
$env:PGPASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:DB_PASSWORD = $env:PGPASSWORD
$env:DB_USER = 'check_user'
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:15432/postgres'
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:PORT = '18080'
$env:API_TARGET = 'http://127.0.0.1:18080'
$version = ([xml](Get-Content "$root/backend/pom.xml" -Raw)).project.version
$jar = "$root/backend/target/careeros-$version.jar"
$env:CAREEROS_OUTBOX = Join-Path $work "outbox"
$env:RESUME_DIRECTORY = Join-Path $work "private-files"
$pgStarted = $false
$api = $null
Push-Location "$root/frontend"
try {
    $env:PGPASSWORD | Set-Content "$work/password" -Encoding ascii
    initdb -D "$work/data" -U check_user --locale=C -E UTF8 --auth=scram-sha-256 --pwfile="$work/password" | Out-Null
    Remove-Item -LiteralPath "$work/password"
    $options = '-p 15432 -h 127.0.0.1'
    if ($IsLinux) { $options += ' -c unix_socket_directories=' }
    pg_ctl -D "$work/data" -l "$work/database.log" -o $options -w start
    $pgStarted = $true
    if (!$IntegrationOnly) {
        $env:CAREEROS_SMOKE_ADMIN = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
    }
    mvn -B -ntp -f "$root/backend/pom.xml" "-Dtest=*IT" test jacoco:report *> "$work/integration.log"
    if ($IntegrationOnly) { return }
    $window = $IsWindows ? @{WindowStyle='Hidden'} : @{}
    $api = Start-Process java @window -ArgumentList "-jar `"$jar`"" -PassThru -RedirectStandardOutput "$work/api.log" -RedirectStandardError "$work/error.log"
    $ready = $false
    for ($i=0; $i -lt 90; $i++) {
        if ($api.HasExited) { break }
        try {
            $health = Invoke-RestMethod "$env:API_TARGET/actuator/health" -TimeoutSec 2
            if ($health.status -eq 'UP') { $ready = $true; break }
        } catch { Write-Verbose "Waiting for Spring Boot" }
        Start-Sleep 1
    }
    if (!$ready) { throw "API failed to start. See $work/api.log" }
    if (Select-String -Quiet -Path "$work/api.log" -Pattern 'Flyway upgrade recommended') { throw 'Unsupported PostgreSQL version' }
    if (@($health.PSObject.Properties.Name).Count -ne 1) { throw 'Health detail leak' }
    $spec = Invoke-RestMethod "$env:API_TARGET/v3/api-docs"
    if (!$spec.openapi -or $spec.components.securitySchemes.accessToken.scheme -ne 'bearer') {
        throw 'Missing OpenAPI or token scheme'
    }
    $requiredFields = @{applications='company'; interviews='startsAt'; skills='proficiency'; goals='milestones'}
    foreach ($resource in $requiredFields.Keys) {
        $operation = $spec.paths."/api/v1/$resource".post
        $schema = $operation.requestBody.content.'application/json'.schema.'$ref'.Split('/')[-1]
        if (!$operation.security -or $spec.components.schemas.$schema.properties.PSObject.Properties.Name -notcontains $requiredFields[$resource]) {
            throw "Incorrect OpenAPI contract for $resource"
        }
    }
    foreach ($path in 'resumes','notifications','dashboard','ai/settings','jobs','community/posts','admin/overview') {
        if (!$spec.paths."/api/v1/$path".get.security) { throw "Missing protected GET /$path" }
    }
    Write-Output 'OpenAPI schemas and authorization passed.'
    if ((Invoke-WebRequest "$env:API_TARGET/actuator/env" -SkipHttpErrorCheck).StatusCode -ne 401) { throw 'Unexpected actuator access' }
    $denied=Invoke-WebRequest "$env:API_TARGET/api/v1/auth/refresh" -Method Post -SkipHttpErrorCheck
    if ($denied.StatusCode -ne 403 -or $denied.RawContentLength -ne 0) { throw 'Incorrect CSRF denial' }
    psql -X -v ON_ERROR_STOP=1 -h 127.0.0.1 -p 15432 -U check_user -d postgres -f "$PSScriptRoot/check.sql"
    Remove-Item Env:PGPASSWORD, Env:DB_PASSWORD
    & $npm run e2e
} finally {
    $env:CAREEROS_SMOKE_ADMIN = $null
    if ($api -and !$api.HasExited) { $api.Kill(); $api.WaitForExit() }
    if ($pgStarted) { pg_ctl -D "$work/data" -m fast -w stop }
    Pop-Location
}
