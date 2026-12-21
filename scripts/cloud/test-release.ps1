#Requires -Version 7.4
# Offline operator policy tests. Run in a separate process from live setup.
$ErrorActionPreference='Stop'
. "$PSScriptRoot/release.ps1"
function gh {
    $query=$args -join ' '
    if ($query -match '^api repos/[^ ]+/git/ref/heads/main ') { return $scenario.head }
    if ($query -match '^api repos/[^ ]+ --jq [.]private$') { return $scenario.private }
    if ($query -match '^run list ') { return '[{"databaseId":1}]' }
    if ($query -match '^run view ') { return ($scenario.run | ConvertTo-Json -Depth 5 -Compress) }
    throw 'Unexpected GitHub operation'
}
$cases='ok','public','stale','wrongSha','missing','skipped','failed','pr','running','wrongBranch'
foreach ($case in $cases) {
    $scenario=@{
        private='true';head=$revision
        run=@{
            headSha=$revision;headBranch='main';status='completed';conclusion='success';event='push'
            jobs=@('Regression and security','Compose image builds','Verify release commit' | ForEach-Object {
                @{name=$_;conclusion='success'}
            })
        }
    }
    switch ($case) {
        'public' { $scenario.private='false' }
        'stale' { $scenario.head='b'*40 }
        'wrongSha' { $scenario.run.headSha='c'*40 }
        'missing' { $scenario.run.jobs=$scenario.run.jobs[0..1] }
        'skipped' { $scenario.run.jobs[2].conclusion='skipped' }
        'failed' { $scenario.run.jobs[1].conclusion='failure' }
        'pr' { $scenario.run.event='pull_request' }
        'running' { $scenario.run.status='in_progress' }
        'wrongBranch' { $scenario.run.headBranch='topic' }
    }
    $ok=$false
    try { Assert-Release; $ok=$true } catch {
        if ($_.Exception.Message -notin 'Private repository check failed','CI gate incomplete',
            'Required check missing','Stale release') { throw }
    }
    if ($ok -ne ($case -eq 'ok')) { throw "Unexpected release decision for $case" }
}
Write-Output "Passed $($cases.Count) offline operator gate cases."

. "$PSScriptRoot/render-policy.ps1"
$fixture=@{
    id='srv-test';ownerId='tea-test';type='web_service';repo="$repo.git";branch='main'
    name='careeros-api';rootDir='backend';autoDeployTrigger='off'
    serviceDetails=@{
        plan='free';region='singapore';runtime='docker';healthCheckPath='/actuator/health'
        url='https://careeros-api-test.onrender.com'
        envSpecificDetails=@{dockerContext='.';dockerfilePath='./Dockerfile';dockerCommand=''}
    }
}
$invalid=@{
    ownerId='tea-other';repo='https://example.invalid/CareerOS';branch='develop';name='other-api'
    rootDir='other';autoDeployTrigger='commit';type='worker'
    'serviceDetails.plan'='starter';'serviceDetails.disk'=@{sizeGB=1};'serviceDetails.region'='oregon'
    'serviceDetails.healthCheckPath'='/';'serviceDetails.runtime'='node'
    'serviceDetails.url'='https://careeros-api.onrender.com.example.invalid'
    'serviceDetails.envSpecificDetails.dockerCommand'='override'
    'serviceDetails.envSpecificDetails.dockerfilePath'='./wrong';'serviceDetails.envSpecificDetails.dockerContext'='..'
}
if (@(Get-ServiceProblems $fixture 'tea-test' $repo).Count) { throw 'Good Render service rejected' }
foreach ($field in $invalid.Keys) {
    $copy=$fixture | ConvertTo-Json -Depth 6 | ConvertFrom-Json -AsHashtable
    $parent=$copy
    $parts=$field.Split('.')
    for ($i=0;$i -lt $parts.Length-1;$i++) { $parent=$parent[$parts[$i]] }
    $parent[$parts[-1]]=$invalid[$field]
    if (!@(Get-ServiceProblems $copy 'tea-test' $repo).Count) { throw "Bad Render service accepted for $field" }
}
Write-Output "Passed $($invalid.Count+1) offline Render configuration decisions."
