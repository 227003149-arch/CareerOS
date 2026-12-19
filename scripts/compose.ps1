#Requires -Version 7.4
param(
    [ValidateSet('up','status','stop','code','verify')]
    [string]$Action='up',
    [ValidateSet('verify','reset','email')]
    [string]$Purpose='verify',
    [ValidatePattern('^careeros-m10-[a-f0-9]{10}$')]
    [string]$TestProject
)

$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$previous=@{}
foreach ($key in 'DOCKER_CONFIG','DOCKER_AUTH_CONFIG','DOCKER_HOST','DOCKER_CONTEXT',
    'COMPOSE_DISABLE_ENV_FILE','COMPOSE_ENV_FILES','COMPOSE_PROJECT_NAME',
    'CAREEROS_WEB_PORT','CAREEROS_DB_PORT','RESUME_QUOTA_BYTES') {
    $previous[$key]=[Environment]::GetEnvironmentVariable($key)
}
Push-Location $root
try {
    $env:DOCKER_CONFIG=(New-Item -ItemType Directory -Force ".local/docker-$([guid]::NewGuid())").FullName
    $env:DOCKER_AUTH_CONFIG='{}'
    $env:DOCKER_HOST='npipe:////./pipe/dockerDesktopLinuxEngine'
    $env:DOCKER_CONTEXT=$null
    $env:COMPOSE_DISABLE_ENV_FILE='1'
    $env:COMPOSE_ENV_FILES=$null
    $env:COMPOSE_PROJECT_NAME='careeros'
    if ($Action -eq 'verify') {
        if (!$TestProject) { $TestProject='careeros-m10-'+[guid]::NewGuid().ToString('N').Substring(0,10) }
        $env:COMPOSE_PROJECT_NAME=$TestProject
        $env:CAREEROS_WEB_PORT='15174'
        $env:CAREEROS_DB_PORT='15433'
        $env:RESUME_QUOTA_BYTES='10485760'
        Write-Output "Isolated verification project $env:COMPOSE_PROJECT_NAME"
    } elseif ($TestProject) { throw 'TestProject is only supported for verification.' }

    $compose=@('compose','-f','docker-compose.yml','-p',$env:COMPOSE_PROJECT_NAME)
    docker @compose config --quiet
    switch ($Action) {
        'status' { docker @compose ps -a }
        'stop' { docker @compose stop }
        'code' {
            $email=(Read-Host 'Synthetic email used for this request').Trim().ToLowerInvariant()
            $digest=[Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($email))
            $file="/tmp/outbox/$Purpose-$([Convert]::ToHexString($digest).ToLowerInvariant()).code"
            $code=docker @compose exec -T backend cat $file 2>$null
            if (!$code) { throw 'Local code unavailable. Request a fresh code in the app.' }
            Set-Clipboard -Value $code
            Write-Output 'Local code copied. Paste once, then clear your clipboard and history.'
        }
        { $_ -in 'up','verify' } {
            docker @compose build
            try {
                docker @compose up -d --no-build --wait --wait-timeout 240
                docker @compose ps
                if ($Action -eq 'verify') {
                    node frontend/tests/compose.js
                } else {
                    $port=$env:CAREEROS_WEB_PORT ? $env:CAREEROS_WEB_PORT : '5173'
                    Write-Output "Open http://127.0.0.1:$port/"
                }
            } finally {
                # Only dispose of this verification project's containers and networks.
                if ($Action -eq 'verify') { docker @compose down }
            }
        }
    }
} finally {
    foreach ($key in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process')
    }
    Pop-Location
}
