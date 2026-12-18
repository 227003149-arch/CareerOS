# Project-local CPU inference, with a temporary loopback credential shared only for this run.
param([switch]$Verify)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$files=Join-Path $root '.local/inference'
$model=Join-Path $files 'qwen.gguf'
$exe=Join-Path $files 'runtime/llama-server.exe'
if ((Get-FileHash -LiteralPath $model).Hash -ne '6A1A2EB6D15622BF3C96857206351BA97E1AF16C30D7A74EE38970E434E9407E' -or
    (Get-FileHash -LiteralPath $exe).Hash -ne '5112DD775D8689F0FB4383C5353DB9AC1E652EF98639B82B508FC306DF721C4E') {
    throw 'Local inference files do not match the reviewed build.'
}
$prior=@{}
foreach ($name in 'LLAMA_API_KEY','CAREEROS_LOCAL_KEY','CAREEROS_AI_TIMEOUT_MS') {
    $prior[$name]=[Environment]::GetEnvironmentVariable($name)
}
$server=$null
try {
    $env:LLAMA_API_KEY=[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    $server=Start-Process -WindowStyle Hidden -FilePath $exe -WorkingDirectory $files -PassThru -ArgumentList @(
        '-m','qwen.gguf','--offline','--no-webui','--no-slots','--no-cache-prompt','--cache-ram','0',
        '--host','127.0.0.1','--port','18091','-np','1','-c','4096','-t','4','--log-disable'
    )
    $env:CAREEROS_LOCAL_KEY=$env:LLAMA_API_KEY
    $env:LLAMA_API_KEY=$null
    $env:CAREEROS_AI_TIMEOUT_MS='60000'
    $ready=$false
    for ($i=0; $i -lt 60; $i++) {
        Start-Sleep 1
        if ($server.HasExited) { break }
        try {
            $health=Invoke-RestMethod http://127.0.0.1:18091/health -NoProxy -TimeoutSec 2
            if ($health.status -eq 'ok') { $ready=$true; break }
        } catch { Write-Verbose 'Waiting for local CPU model' }
    }
    if (!$ready -or $server.HasExited) { throw 'Offline model did not start on loopback port 18091.' }
    Write-Output 'Offline model ready on loopback.'
    if ($Verify) { & "$PSScriptRoot/verify-vector.ps1" }
    else { mvn.cmd -f "$root/backend/pom.xml" spring-boot:run }
} finally {
    if ($server -and !$server.HasExited) { $server.Kill(); $server.WaitForExit() }
    foreach ($name in $prior.Keys) {
        [Environment]::SetEnvironmentVariable($name,$prior[$name],'Process')
    }
}
