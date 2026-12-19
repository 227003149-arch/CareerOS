#Requires -Version 7.4
# Run in a fresh PowerShell process. Never use credentials from an interactive app.
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$shell=Join-Path $PSHOME 'pwsh.exe'
$previousReport=$env:CAREEROS_BROWSER_REPORT
Push-Location $root
try {
    & "$PSScriptRoot/check-secrets.ps1"
    mvn.cmd -B -ntp -o -f backend/pom.xml clean verify *> backend/verify.log
    Write-Output 'Clean Java unit suite passed.'
    Push-Location frontend
    try {
        npm.cmd ci --offline --no-audit --no-fund
        npm.cmd ls --all --offline *> ../backend/npm-tree.log
        npm.cmd run lint
        npm.cmd test -- --reporter=default --reporter=json --outputFile.json=../backend/target/vitest.json *> ../backend/ui-test.log
        npm.cmd run build
    } finally { Pop-Location }
    $env:CAREEROS_BROWSER_REPORT=Join-Path $root 'backend/target/native-edge.json'
    & $shell -NoProfile -File "$PSScriptRoot/smoke.ps1"
    $env:CAREEROS_BROWSER_REPORT=Join-Path $root 'backend/target/vector-edge.json'
    & $shell -NoProfile -File "$PSScriptRoot/local-model.ps1" -Verify *> backend/live.log
    & "$PSScriptRoot/check-coverage.ps1"
    & "$PSScriptRoot/check-dependencies.ps1"
    Write-Output 'All local regression gates passed.'
} finally {
    $env:CAREEROS_BROWSER_REPORT=$previousReport
    Pop-Location
}
