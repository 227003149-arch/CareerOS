# Run after the native smoke script finishes. This check also drives Edge through Vite.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path $PSScriptRoot
$anonymous = Join-Path $root "backend/target/docker-check-$([guid]::NewGuid())"
New-Item -ItemType Directory -Path $anonymous -Force | Out-Null
$previous = @{}
foreach ($key in 'DOCKER_CONFIG','DOCKER_AUTH_CONFIG','DOCKER_HOST','DOCKER_CONTEXT') {
    $previous[$key] = [Environment]::GetEnvironmentVariable($key)
}
try {
    $env:DOCKER_CONFIG = $anonymous
    $env:DOCKER_AUTH_CONFIG = '{}'
    $env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
    $env:DOCKER_CONTEXT = $null
    docker version --format '{{.Server.Version}}'
    mvn.cmd -B -ntp -f "$root/backend/pom.xml" "-Dtest=PgvectorCheck" test jacoco:report
} finally {
    foreach ($key in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process')
    }
}
