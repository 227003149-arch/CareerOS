# Run after native smoke. Exercise the real browser and pgvector with isolated credentials.
param([switch]$Fixture)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path $PSScriptRoot
$anonymous = Join-Path $root "backend/target/docker-check-$([guid]::NewGuid())"
New-Item -ItemType Directory -Path $anonymous -Force | Out-Null
$previous = @{}
foreach ($key in 'DOCKER_CONFIG','DOCKER_AUTH_CONFIG','DOCKER_HOST','DOCKER_CONTEXT','CAREEROS_CI_FIXTURE') {
    $previous[$key] = [Environment]::GetEnvironmentVariable($key)
}
try {
    $env:DOCKER_CONFIG = $anonymous
    $env:DOCKER_AUTH_CONFIG = '{}'
    $env:DOCKER_HOST = $IsWindows ? 'npipe:////./pipe/dockerDesktopLinuxEngine' : 'unix:///var/run/docker.sock'
    $env:CAREEROS_CI_FIXTURE = $Fixture ? 'true' : $null
    $env:DOCKER_CONTEXT = $null
    docker version --format '{{.Server.Version}}'
    mvn -B -ntp -f "$root/backend/pom.xml" "-Dtest=PgvectorCheck" test jacoco:report
} finally {
    foreach ($key in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process')
    }
}
