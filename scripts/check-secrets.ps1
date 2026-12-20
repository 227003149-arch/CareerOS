#Requires -Version 7.4
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$false
$root=Split-Path $PSScriptRoot
if ($IsWindows) {
    $scanner=Join-Path $root '.local/checks/gitleaks/gitleaks.exe'
    $digest='17157E2EE8B76FC8B1D8BEE607A250E34B8A8023C8BC81822D4B5EE4D78FCB7C'
} else {
    $scanner=Join-Path $root '.local/checks/gitleaks/gitleaks'
    $digest='88F91962AA2F93AC6AB281D553B9E125F5197BBBCE38F9F2437F7299C32E5509'
}
if ((Get-FileHash $scanner).Hash -ne $digest) { throw 'Gitleaks verification failed' }
if ($env:GITLEAKS_CONFIG -or $env:GITLEAKS_CONFIG_TOML -or (Test-Path "$root/.gitleaks.toml") -or (Test-Path "$root/.gitleaksignore")) {
    throw 'Review Gitleaks configuration before changing the default rules.'
}
$flags=@('--no-banner','--ignore-gitleaks-allow','--redact=100','--exit-code=21')
function Confirm-Scan($scope,$code) {
    if ($code -eq 21) { throw "Potential credential in $scope. Stop and investigate privately. Revoke exposed credentials." }
    if ($code -ne 0) { throw "Could not scan $scope." }
    Write-Output "Gitleaks passed for $scope."
}
Push-Location $root
try {
    # Keep all diagnostic output private, including filenames and commit metadata.
    $count=git rev-list --count --all
    if ($LASTEXITCODE -or [int]$count -lt 1 -or (git rev-parse --is-shallow-repository) -ne 'false') { throw 'Full local Git history required' }
    $history=git log --all --full-history --format= --name-only
    if ($LASTEXITCODE) { throw 'Cannot read history' }
    $files=git -c core.quotePath=false ls-files --cached --others --exclude-standard
    if ($LASTEXITCODE -or !$files.Count) { throw 'Cannot list repository files' }
    $forbidden='(^|/)(\.env(?!\.example$)(\..*)?|\.npmrc|\.netrc|id_rsa|id_ed25519|credentials\.json|\.local|target|node_modules|test-results|coverage|dist)(/|$)|\.(pem|key|p12|pfx|jks|code|log|pdf|dump|sql\.gz)$'
    if (($files+$history) -match $forbidden) { throw 'Private or generated file in repository inventory. Inspect privately.' }
    $summary=& $scanner git '--log-opts=--all --full-history' @flags 2>&1
    Confirm-Scan 'Git history' $LASTEXITCODE
    if (($summary -join ' ') -notmatch "\b$count commits? scanned") { throw 'Incomplete Git scan' }
    & $scanner git --staged @flags *> $null
    Confirm-Scan 'staged changes' $LASTEXITCODE
    # Include untracked source files and local edits, never ignored test data or the user's home.
    $files | ForEach-Object {
        if (Test-Path -LiteralPath $_ -PathType Leaf) {
            if ((Get-Item -Force -LiteralPath $_).Attributes -band [IO.FileAttributes]::ReparsePoint) {
                if ((Get-Item -Force -LiteralPath $_).LinkType) { throw 'Review repository link' }
            }
            [IO.File]::ReadAllText((Join-Path $root $_))
        }
    } | & $scanner stdin @flags *> $null
    Confirm-Scan 'working files' $LASTEXITCODE
    Write-Output "$count commits and $($files.Count) working paths checked."
} finally { Pop-Location }
