# Run in a fresh pwsh process after mvn verify and npm ci.
param([string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin')
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path $PSScriptRoot
$work = Join-Path $root "backend/target/check-$([guid]::NewGuid())"
New-Item -ItemType Directory $work | Out-Null
$env:Path = "$PgBin;$env:Path"
$env:PGPASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:DB_PASSWORD = $env:PGPASSWORD
$env:DB_USER = 'check_user'
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:15432/postgres'
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:PORT = '18080'
$env:API_TARGET = 'http://127.0.0.1:18080'
$jar = (Get-Item "$root/backend/target/careeros-0.2.0.jar").FullName
$env:CAREEROS_OUTBOX = Join-Path $work "outbox"
$pgStarted = $false
$api = $null
Push-Location "$root/frontend"
try {
    $env:PGPASSWORD | Set-Content "$work/password" -Encoding ascii
    initdb -D "$work/data" -U check_user --locale=C -E UTF8 --auth=scram-sha-256 --pwfile="$work/password" | Out-Null
    Remove-Item -LiteralPath "$work/password"
    pg_ctl -D "$work/data" -l "$work/database.log" -o "-p 15432 -h 127.0.0.1" -w start
    $pgStarted = $true
    mvn.cmd -B -ntp -f "$root/backend/pom.xml" "-Dtest=IdentityIT" test jacoco:report *> "$work/integration.log"
    $api = Start-Process java -ArgumentList "-jar `"$jar`"" -WindowStyle Hidden -PassThru -RedirectStandardOutput "$work/api.log" -RedirectStandardError "$work/error.log"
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
    if (!(Invoke-RestMethod "$env:API_TARGET/v3/api-docs").openapi) { throw 'OpenAPI unavailable' }
    if ((Invoke-WebRequest "$env:API_TARGET/actuator/env" -SkipHttpErrorCheck).StatusCode -ne 401) { throw 'Unexpected actuator access' }
    psql -X -v ON_ERROR_STOP=1 -h 127.0.0.1 -p 15432 -U check_user -d postgres -f "$PSScriptRoot/check.sql"
    Remove-Item Env:PGPASSWORD, Env:DB_PASSWORD
    npm.cmd run e2e
} finally {
    if ($api -and !$api.HasExited) { $api.Kill(); $api.WaitForExit() }
    if ($pgStarted) { pg_ctl -D "$work/data" -m fast -w stop }
    Pop-Location
}
