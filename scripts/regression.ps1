#Requires -Version 7.4
# The hosted run uses public package caches and a controlled test-only chat response.
param([switch]$Fixture,[switch]$FetchDependencies)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$shell=Join-Path $PSHOME ($IsWindows ? 'pwsh.exe' : 'pwsh')
$npm=$IsWindows ? 'npm.cmd' : 'npm'
$mavenFlags=@()
$npmFlags=@()
if (!$FetchDependencies) {
    $mavenFlags+='-o'
    $npmFlags+='--offline'
}
if ($env:CAREEROS_LOCAL_KEY -or $env:LLAMA_API_KEY) { throw 'Run regression without interactive credentials.' }
$previousReport=$env:CAREEROS_BROWSER_REPORT
Push-Location $root
try {
    & "$PSScriptRoot/check-secrets.ps1"
    mvn -B -ntp @mavenFlags -f backend/pom.xml clean verify *> backend/verify.log
    Write-Output 'Clean Java unit suite passed.'
    Push-Location frontend
    try {
        & $npm ci @npmFlags --no-audit --no-fund
        & $npm ls --all --offline *> ../backend/npm-tree.log
        & $npm run lint
        & $npm test -- --reporter=default --reporter=json --outputFile.json=../backend/target/vitest.json *> ../backend/ui-test.log
        & $npm run build
    } finally { Pop-Location }
    $env:CAREEROS_BROWSER_REPORT=Join-Path $root 'backend/target/native-edge.json'
    & $shell -NoProfile -File "$PSScriptRoot/smoke.ps1"
    $env:CAREEROS_BROWSER_REPORT=Join-Path $root 'backend/target/vector-edge.json'
    if ($Fixture) {
        Write-Output 'Running pgvector and browser checks with controlled chat responses.'
        & $shell -NoProfile -File "$PSScriptRoot/verify-vector.ps1" -Fixture *> backend/live.log
    } else {
        & $shell -NoProfile -File "$PSScriptRoot/local-model.ps1" -Verify *> backend/live.log
    }
    & "$PSScriptRoot/check-coverage.ps1"
    & "$PSScriptRoot/check-dependencies.ps1"
    Write-Output 'All local regression gates passed.'
} finally {
    $env:CAREEROS_BROWSER_REPORT=$previousReport
    Pop-Location
}
