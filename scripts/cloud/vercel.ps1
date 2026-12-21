#Requires -Version 7.4
. "$PSScriptRoot/release.ps1"
$provider='vercel'
$endpoint='https://api.vercel.com'
$auth=@{}
$stage='verified Render deployment'
try {
    $api=Get-Content "$checks/render-live.json" -Raw | ConvertFrom-Json
    if ($api.sha -cne $revision -or $api.origin -cnotmatch '^https://careeros-[a-z0-9-]+[.]onrender[.]com$') { throw 'Wrong origin' }
    $health=Invoke-RestMethod "$($api.origin)/actuator/health" -NoProxy -MaximumRedirection 0 -TimeoutSec 110
    if ($health.status -cne 'UP') { throw 'Health check failed' }
    $stage='demo build'
    & npm.cmd --prefix frontend run build -- --mode demo *> "$root/backend/m13-build.log"
    if ($LASTEXITCODE) { throw 'Build failed' }
    $files=& "$PSScriptRoot/site.ps1" -Origin $api.origin
    $stage='private input'
    Write-DeploymentStatus 'Waiting for the temporary Vercel Hobby token.'
    $token=(Read-Host 'Personal Vercel Hobby token (masked, never saved)' -MaskInput).Trim()
    if (!$token -or $token -match '\s') { throw 'Missing input' }
    $auth.Authorization="Bearer $token"
    $token=$null
    $stage='Hobby team lookup'
    $teams=@((Invoke-ProviderApi '/v2/teams').teams)
    if ($teams.Count -gt 1) {
        Write-DeploymentStatus 'Choose the personal Hobby team privately in PowerShell.'
        $selected=Read-Host 'Personal Hobby team slug'
        $teams=@($teams | Where-Object slug -ceq $selected)
    }
    if ($teams.Count -ne 1 -or $teams[0].id -cnotmatch '^team_[a-zA-Z0-9]+$') { throw 'Team selection' }
    $team=$teams[0].id
    $stage='Hobby plan verification'
    $details=Invoke-ProviderApi "/v2/teams/$team"
    if ($details.id -cne $team -or $details.billing.plan -cne 'hobby') { throw 'Hobby required' }
    $stage='GitHub release gate'
    Write-DeploymentStatus 'Vercel Hobby confirmed. Checking the private main release.'
    Assert-Release
    $stage='static deployment'
    $namePath="$checks/vercel-name.txt"
    if (!(Test-Path $namePath)) {
        Set-Content -LiteralPath $namePath -Value ('careeros-'+[guid]::NewGuid().ToString('N').Substring(0,10))
    }
    $name=(Get-Content $namePath -Raw).Trim()
    if ($name -cnotmatch '^careeros-[a-f0-9]{10}$') { throw 'Project name invalid' }
    $result=Invoke-ProviderApi "/v13/deployments?teamId=$team" @{
        name=$name;target='production';files=$files;meta=@{release=$revision}
        projectSettings=@{framework=$null;buildCommand='';installCommand='';outputDirectory='.'}
    }
    $id=$result.id
    if ($id -cnotmatch '^dpl_[a-zA-Z0-9]+$') { throw 'Deployment missing' }
    $stage='Vercel build and alias'
    for ($n=0;$n -lt 60;$n++) {
        $dep=Invoke-ProviderApi "/v13/deployments/${id}?teamId=$team"
        if ($dep.readyState -ceq 'READY' -and $dep.alias.Count) { break }
        if ($dep.readyState -in 'ERROR','CANCELED') { throw 'Deployment stopped' }
        Start-Sleep -Seconds 5
    }
    $alias=@($dep.alias | Where-Object { $_ -cmatch "^$name(-[a-z0-9-]+)?[.]vercel[.]app$" } | Sort-Object Length)[0]
    if ($dep.readyState -cne 'READY' -or !$alias -or $dep.meta.release -cne $revision) { throw 'Missing public alias' }
    Set-Content -LiteralPath "$checks/vercel-live.json" -Value (@{origin="https://$alias";sha=$revision} | ConvertTo-Json -Compress)
    Write-DeploymentStatus "Vercel Hobby ready at https://$alias for $revision."
} catch {
    Write-DeploymentFailure $_
    exit 1
} finally {
    $auth.Clear()
    $token=$null
}
