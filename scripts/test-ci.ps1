#Requires -Version 7.4
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$dir=Join-Path $root '.local/checks/ci'
New-Item -ItemType Directory -Force $dir | Out-Null
$platform=$IsWindows ? 'windows_amd64.zip' : 'linux_amd64.tar.gz'
$hash=$IsWindows ? '6e7241b51e6817ea6a047693d8e6fed13b31819c9a0dd6c5a726e1592d22f6e9' :
    '8aca8db96f1b94770f1b0d72b6dddcb1ebb8123cb3712530b08cc387b349a3d8'
$archive=Join-Path $dir ($IsWindows ? 'actionlint.zip' : 'actionlint.tar.gz')
if (!(Test-Path $archive)) {
    $url="https://github.com/rhysd/actionlint/releases/download/v1.7.12/actionlint_1.7.12_$platform"
    Invoke-WebRequest -NoProxy $url -OutFile "$archive.part" -TimeoutSec 180
    if ((Get-FileHash "$archive.part").Hash -ne $hash) { throw 'Unexpected actionlint download' }
    [IO.File]::Move("$archive.part",$archive)
}
if ((Get-FileHash $archive).Hash -ne $hash) { throw 'Unexpected actionlint archive' }
if ($IsWindows) {
    Expand-Archive $archive -DestinationPath "$dir/actionlint" -Force
    $binary=Join-Path $dir 'actionlint/actionlint.exe'
} else {
    tar -xzf $archive -C $dir actionlint
    $binary=Join-Path $dir 'actionlint'
}

$workflows=Get-ChildItem "$root/.github/workflows" -File | Where-Object Extension -In '.yaml','.yml'
if (!$workflows) { throw 'Missing workflows' }
& $binary -color=false $workflows.FullName
foreach ($file in $workflows) {
    $source=Get-Content $file.FullName -Raw
    if ($source -match '(?m)^\s*(pull_request_target|workflow_run|continue-on-error)\s*:' -or
        $source -match '(?m)^\s*-?\s*uses:\s*(?![^\s]+@[a-f0-9]{40}\s)\S+' -or
        $source -match '(?m)^\s*(?:[a-z-]+:\s*write|permissions:\s*write-all)\s*$') {
        throw 'Review untrusted triggers, action pins, permissions and failed-step handling.'
    }
}
Write-Output 'Workflow lint and policy checks passed.'

. "$PSScriptRoot/scan-count.ps1"
Confirm-HistoryCount '1 commit scanned.' 1
Confirm-HistoryCount "`e[32mINF`e[0m `e[1m12 commits scanned.`e[0m" 12
foreach ($summary in '','2 commits scanned.','112 commits scanned.','12 commits scanned. 1 commit scanned.') {
    $blocked=$false
    try { Confirm-HistoryCount $summary 12 } catch { $blocked=$true }
    if (!$blocked) { throw 'Unexpected history count accepted' }
}
Write-Output 'History count checks passed for plain, colored, missing and incorrect output.'

$sha='a'*40
$valid=@{Event='push'; Ref='refs/heads/main'; Regression='success'; Images='success'
    Tested=$sha; Current=$sha; Checkout=$sha}
$gate=Join-Path $PSScriptRoot 'release-gate.ps1'
foreach ($eventName in 'push','workflow_dispatch') {
    $case=$valid.Clone()
    $case.Event=$eventName
    if ((& $gate @case) -cne $sha) { throw 'Incorrect release SHA' }
}
$invalid=@(
    @{Event='pull_request'}, @{Event='pull_request_target'}, @{Ref='refs/heads/feature'},
    @{Ref='refs/tags/main'}, @{Current='b'*40}, @{Checkout='c'*40}, @{Tested=''},
    @{Tested='bad'; Current='bad'; Checkout='bad'}
)
foreach ($result in 'failure','cancelled','skipped','') {
    $invalid+=@{Regression=$result}
    $invalid+=@{Images=$result}
}
foreach ($override in $invalid) {
    $case=$valid.Clone()
    foreach ($key in $override.Keys) { $case[$key]=$override[$key] }
    $blocked=$false
    try { & $gate @case | Out-Null } catch { $blocked=$true }
    if (!$blocked) { throw 'Release policy allowed an ineligible run' }
}
Write-Output "Release policy passed 2 positive and $($invalid.Count) negative cases."

# Keep the operator's HTTP and input prompts mocked in CI.
& "$PSScriptRoot/test-brevo.ps1"
