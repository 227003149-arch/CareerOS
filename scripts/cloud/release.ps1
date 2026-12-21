#Requires -Version 7.4
# Common checks for an operator-initiated deployment. No tokens in source or command arguments.
$ErrorActionPreference='Stop'
$VerbosePreference='SilentlyContinue'
$DebugPreference='SilentlyContinue'
$ProgressPreference='SilentlyContinue'
$root=Split-Path (Split-Path $PSScriptRoot)
Set-Location $root
$checks=(New-Item -ItemType Directory -Force "$root/.local/checks").FullName
$repo=git remote get-url origin
if ($repo -cnotmatch '^https://github[.]com/[A-Za-z0-9-]+/CareerOS(?:[.]git)?$') { throw 'Unexpected remote' }
$repo=$repo -replace '[.]git$',''
$slug=$repo.Substring('https://github.com/'.Length)
$revision=git rev-parse HEAD
$env:GH_PROMPT_DISABLED='1'
function Assert-Release {
    if ($revision -cnotmatch '^[0-9a-f]{40}$' -or (git rev-parse HEAD) -cne $revision -or
        (git branch --show-current) -cne 'main' -or (git status --porcelain -- backend/src backend/Dockerfile backend/pom.xml frontend .github scripts/cloud/site.ps1)) {
        throw 'Checkout changed'
    }
    $private=gh api "repos/$slug" --jq .private 2>$null
    if ($LASTEXITCODE -or $private -cne 'true') { throw 'Private repository check failed' }
    $runs=gh run list --repo $slug --workflow ci.yml --branch main --commit $revision --limit 1 --json databaseId 2>$null | ConvertFrom-Json
    if ($LASTEXITCODE -or !$runs) { throw 'Missing release run' }
    $run=gh run view (@($runs)[0].databaseId) --repo $slug --json headSha,headBranch,status,conclusion,event,jobs 2>$null | ConvertFrom-Json
    if ($LASTEXITCODE -or $run.headSha -cne $revision -or $run.status -cne 'completed' -or
        $run.conclusion -cne 'success' -or $run.headBranch -cne 'main' -or $run.event -notin 'push','workflow_dispatch') {
        throw 'CI gate incomplete'
    }
    foreach ($job in 'Regression and security','Compose image builds','Verify release commit') {
        if (@($run.jobs | Where-Object { $_.name -ceq $job -and $_.conclusion -ceq 'success' }).Count -ne 1) {
            throw 'Required check missing'
        }
    }
    $head=gh api "repos/$slug/git/ref/heads/main" --jq .object.sha 2>$null
    if ($LASTEXITCODE -or $head -cne $revision) { throw 'Stale release' }
}
function Write-DeploymentStatus([string]$Text) {
    Set-Content -LiteralPath "$checks/$provider-status.txt" -Value $Text -Encoding ascii
    Write-Output $Text
}
function Invoke-ProviderApi([string]$Path,$Body=$null,[ValidateSet('Post','Put','Patch')][string]$Method='Post') {
    if ($Path -notmatch '^/[a-zA-Z0-9_/?=.&-]+$') { throw 'Invalid endpoint' }
    $options=@{Uri=$endpoint+$Path;Headers=$auth;MaximumRedirection=0;NoProxy=$true;TimeoutSec=80
        ErrorAction='Stop';Verbose=$false;Debug=$false}
    if ($Body) {
        $options.Method=$Method
        $options.ContentType='application/json'
        $options.Body=ConvertTo-Json -InputObject $Body -Depth 18 -Compress
    }
    # Only retry transient reads. Never repeat an ambiguous creation request.
    if (!$Body) {
        for ($i=0;$i -lt 2;$i++) {
            try { return Invoke-RestMethod @options } catch {
                $code=$_.Exception.Response.StatusCode.value__
                if ($code -and $code -notin 429,500,502,503,504) { throw }
                Start-Sleep -Seconds 8
            }
        }
    }
    Invoke-RestMethod @options
}
function Write-DeploymentFailure($Failure) {
    $http=$Failure.Exception.Response.StatusCode.value__
    $info=if ($http) { " HTTP $([int]$http)." } else { " $($Failure.Exception.GetType().Name)." }
    $reason=''
    if ($http) {
        $msg=$Failure.ErrorDetails.Message
        $reason=switch -Regex ($msg) {
            'payment method|credit card|billing information' { ' Payment verification requested.';break }
            'branch.*not found|branch.*exist' { ' Branch unavailable.';break }
            'dockerfile|docker.context|root.dir' { ' Check Docker paths.';break }
            'no.*git.*credential|connect.*git|linked.*github' { ' Git credentials not connected.';break }
            'private.*repo|repo.*not found|repo.*access|access.*repo' { ' Repository not visible to workspace.';break }
            'repository|repo url|github' { ' Check private repository integration.';break }
            'permission|scope' { ' Check permission scope.';break }
            'already exists|already in use' { ' Resource name already in use.';break }
            'invalid.*key|token.*invalid' { ' Check token.';break }
            'vercel.json|rewrites' { ' Check routing configuration.';break }
            'region' { ' Check region availability.';break }
        }
    }
    # Emit only predefined diagnostic words, never a provider response or user-controlled value.
    if ($http -in 400,403,422) {
        $vocabulary=('account access active add an api as at available authorized auto branch build by can cannot check connect connected configure credentials credential create dashboard deploy deployment docker environment error failed find for found free from get git github gitlab given has have hobby in install installed installation integration internal invalid is it key linked log missing must name needs no not of on or owner paid permission permissions plan please private project provider public register render repo repository repositories required requires resource root scope select service services set team the this to token unavailable unknown unsupported url use user valid verify visibility was with workspace you your' -split ' ')
        $words=@([regex]::Matches([string]$msg,'(?i)\b[a-z]+\b') | ForEach-Object { $_.Value.ToLowerInvariant() } |
            Where-Object { $_ -in $vocabulary } | Select-Object -First 35)
        if ($words.Count) { $reason+=" Diagnostic terms [$($words -join ' ')]." }
    }
    Write-DeploymentStatus "Stopped at $stage.$info$reason No paid fallback."
}
