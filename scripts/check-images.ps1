#Requires -Version 7.4
# Use a dedicated project name and local Docker engine. Never run or push the images.
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$previous=@{}
foreach ($key in 'DOCKER_CONFIG','DOCKER_AUTH_CONFIG','DOCKER_HOST','DOCKER_CONTEXT',
    'COMPOSE_DISABLE_ENV_FILE','COMPOSE_ENV_FILES') {
    $previous[$key]=[Environment]::GetEnvironmentVariable($key)
}
Push-Location $root
try {
    $env:DOCKER_CONFIG=(New-Item -ItemType Directory -Force ".local/docker-$([guid]::NewGuid())").FullName
    $env:DOCKER_AUTH_CONFIG='{}'
    $env:DOCKER_HOST=$IsWindows ? 'npipe:////./pipe/dockerDesktopLinuxEngine' : 'unix:///var/run/docker.sock'
    $env:DOCKER_CONTEXT=$null
    $env:COMPOSE_DISABLE_ENV_FILE='1'
    $env:COMPOSE_ENV_FILES=$null
    $compose=@('compose','-f','docker-compose.yml','-p','careeros-ci')
    docker @compose config --quiet
    $config=docker @compose config --format json | ConvertFrom-Json -Depth 60
    docker @compose build *> backend/ci-images.log
    foreach ($name in 'backend','frontend','database') {
        $service=$config.services.$name
        $image="careeros-ci-$name"
        $user=docker image inspect --format '{{.Config.User}}' $image
        $probe=docker image inspect --format '{{if .Config.Healthcheck}}yes{{else}}no{{end}}' $image
        if (!$service.read_only -or $service.cap_drop -notcontains 'ALL' -or
            $service.security_opt -notcontains 'no-new-privileges:true' -or
            !$user -or $user -match '^(root|0+)(:|$)' -or ($probe -ne 'yes' -and !$service.healthcheck.test)) {
            throw "Runtime protections missing for $name"
        }
        if ($name -eq 'backend' -and $service.ports) { throw 'API port published' }
        foreach ($port in $service.ports) {
            if ($port.host_ip -ne '127.0.0.1') { throw 'Unexpected external port binding' }
        }
        Write-Output "$name built with non-root runtime, health probe and restricted access."
    }
} finally {
    foreach ($key in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process')
    }
    Pop-Location
}
