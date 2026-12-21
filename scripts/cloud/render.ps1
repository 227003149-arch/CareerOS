#Requires -Version 7.4
param([string]$ServiceName)
. "$PSScriptRoot/release.ps1"
. "$PSScriptRoot/render-policy.ps1"
$provider='render'
$endpoint='https://api.render.com/v1'
$auth=@{}
$stage='private input'
$marker="$checks/render-service.txt"
try {
    Write-DeploymentStatus 'Waiting for the temporary Render API key. Use a Free workspace without a payment method.'
    Write-Host 'CareerOS | Render Free only. Paste into this masked prompt and press Enter. Keep this window open.'
    $token=(Read-Host 'Render API key for the dedicated Hobby workspace (masked)' -MaskInput).Trim()
    if (!$token -or $token -match '\s') { throw 'Missing input' }
    $auth.Authorization="Bearer $token"
    $token=$null
    Write-DeploymentStatus 'Private input received. Checking Render workspace access.'
    $stage='Render workspace access'
    $owners=@(Invoke-ProviderApi '/owners' | ForEach-Object { $_ } | ForEach-Object { $_.owner })
    if ($owners.Count -gt 1) {
        Write-DeploymentStatus 'Choose the intended no-payment Hobby workspace privately in PowerShell.'
        $choice=Read-Host 'Exact Hobby workspace name'
        $owners=@($owners | Where-Object name -ceq $choice)
    }
    if ($owners.Count -ne 1 -or $owners[0].id -cnotmatch '^(tea|usr)-[a-z0-9]+$') { throw 'Workspace selection' }
    $owner=$owners[0].id
    $stage='service selection'
    for ($attempt=0;$attempt -lt 45;$attempt++) {
        $stage='workspace service lookup'
        $all=@(Invoke-ProviderApi "/services?ownerId=$owner&limit=100" | ForEach-Object { $_ } | ForEach-Object { $_.service })
        $found=@($all | Where-Object { ($_.repo -replace '[.]git$','') -eq $repo -or $_.name -cmatch '^careeros-api(-[a-z0-9-]+)?$' })
        if ($all.Count -ge 100) { $stage='incomplete service list'; throw 'Incomplete' }
        if (Test-Path $marker) {
            $savedId=(Get-Content $marker -Raw).Trim()
            $found=@($found | Where-Object { $_.id -ceq $savedId })
        }
        if ($found.Count -gt 1 -and !$ServiceName) {
            $stage='operator service selection'
            Write-DeploymentStatus 'Select exactly one existing Free service by its public URL in PowerShell.'
            foreach ($item in $found) {
                if ($item.serviceDetails.url -cmatch '^https://careeros-[a-z0-9-]+[.]onrender[.]com$' -and
                    $item.name -match '^careeros(-[a-z0-9-]+)?$' -and $item.serviceDetails.plan -ceq 'free' -and
                    ($item.repo -replace '[.]git$','') -eq $repo) {
                    Write-Host "$($item.name)   $($item.serviceDetails.url)"
                }
            }
            $ServiceName=(Read-Host 'Paste the public URL of the ONE Free service to configure, or press Enter to cancel').Trim()
            if (!$ServiceName) { throw 'No target' }
        }
        if ($ServiceName) {
            $target=$ServiceName.TrimEnd('/')
            $found=@($found | Where-Object { $_.name -eq $target -or $_.serviceDetails.url -eq $target })
            if ($found.Count -ne 1) { $stage='exact service selection'; throw 'No unique service' }
        }
        if ($found.Count -gt 1) { throw 'Ambiguous service' }
        $problems=@('service not visible')
        if ($found.Count -eq 1) {
            $stage='service ID verification'
            $serviceId=$found[0].id
            if ($serviceId -cnotmatch '^srv-[a-z0-9]+$' -or
                ((Test-Path $marker) -and (Get-Content $marker -Raw).Trim() -cne $serviceId)) { throw 'Unexpected service' }
            $service=Invoke-ProviderApi "/services/$serviceId"
            if ($service.id -cne $serviceId) { throw 'Unexpected response' }
            $problems=@(Get-ServiceProblems $service $owner $repo)
            if (!$problems.Count) { break }
            if (!@($problems | Where-Object { $_ -notin 'Manual','Health' }).Count) {
                $stage='GitHub release gate before configuration'
                Assert-Release
                $stage='manual deployment and health path'
                $patch=@{autoDeployTrigger='off';serviceDetails=@{healthCheckPath='/actuator/health'}}
                $null=Invoke-ProviderApi "/services/$serviceId" $patch Patch
                $service=Invoke-ProviderApi "/services/$serviceId"
                if ($service.id -cne $serviceId) { throw 'Unexpected response' }
                $problems=@(Get-ServiceProblems $service $owner $repo)
                if ($problems.Count) { $stage='settings recheck '+($problems -join ', '); throw 'Settings mismatch' }
                break
            }
        }
        $stage='Render settings '+($problems -join ', ')
        Write-DeploymentStatus "Waiting for $stage. Checking again in 20 seconds."
        Start-Sleep -Seconds 20
    }
    if ($problems.Count) { throw 'Unverified service' }
    $details=$service.serviceDetails
    Set-Content -LiteralPath $marker -Value $serviceId
    $stage='encrypted project state'
    $state=Import-Clixml -LiteralPath "$env:LOCALAPPDATA/CareerOS/m12-mumbai.xml"
    if (!$state.key -or !$state.password -or $state.ref -cnotmatch '^[a-z]{20}$' -or
        $state.host -cnotmatch '^aws-[0-9]+-ap-south-1[.]pooler[.]supabase[.]com$') { throw 'Invalid setup' }
    $pem=[IO.File]::ReadAllText("$checks/prod-ca-2021.crt")
    $cert=[Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem($pem)
    if ($cert.GetCertHashString('SHA256') -cne '807025AD50D4ED219D2C9C7D299C004F824EB00CF7F65AFEF607D07B72E6CAFA') {
        throw 'Unexpected database CA'
    }
    $stage='GitHub release gate'
    Write-DeploymentStatus 'Render access confirmed. Checking private main and all required jobs.'
    Assert-Release
    $settings=@{
        SPRING_PROFILES_ACTIVE='prod,vector,cloud'
        SUPABASE_PROJECT_REF=$state.ref
        SUPABASE_POOLER_HOST=$state.host
        SUPABASE_CA_FILE='/etc/secrets/prod-ca-2021.crt'
        SUPABASE_SECRET_KEY=[Net.NetworkCredential]::new('', $state.key).Password
        DB_PASSWORD=[Net.NetworkCredential]::new('', $state.password).Password
        JAVA_TOOL_OPTIONS='-Xms48m -Xmx220m -Xss512k -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:MaxDirectMemorySize=32m -XX:ReservedCodeCacheSize=48m -XX:+ExitOnOutOfMemoryError'
        SERVER_TOMCAT_THREADS_MAX='12'
        SERVER_TOMCAT_THREADS_MIN_SPARE='2'
        SERVER_TOMCAT_MAX_CONNECTIONS='80'
    }
    # Configure a new, dedicated service only. Never replace unrelated settings.
    $ca=$cert.ExportCertificatePem()
    for ($check=0;$check -lt 30;$check++) {
        $stage='existing configuration lookup'
        $vars=@(Invoke-ProviderApi "/services/$serviceId/env-vars?limit=100" | ForEach-Object { $_ } |
            Where-Object { $null -ne $_ } | ForEach-Object { $_.envVar })
        $files=@(Invoke-ProviderApi "/services/$serviceId/secret-files?limit=100" | ForEach-Object { $_ } |
            Where-Object { $null -ne $_ } | ForEach-Object { $_.secretFile })
        $problems=@()
        if ($files.Count -gt 1 -or ($files.Count -and $files[0].name -cne 'prod-ca-2021.crt')) {
            $problems+='unexpected secret file'
        } elseif ($files.Count -and (([string]$files[0].content).Trim().Replace([string][char]13,'') -cne $ca.Trim().Replace([string][char]13,''))) {
            $problems+='unexpected certificate'
        }
        $seen=@()
        foreach ($var in $vars) {
            if (!$var.key) { $problems+='invalid variable response'; continue }
            # The owner identified this unrelated setting. Neither Docker nor the app reads it.
            if ($var.key -eq 'career') { continue }
            if ($var.key -ceq 'PORT' -and $var.value -cmatch '^[1-9][0-9]{3,4}$' -and [int]$var.value -le 65535) { continue }
            if ($var.key -cnotin $settings.Keys) { $problems+='unmanaged variable'; continue }
            if ($var.value -cne $settings[$var.key]) { $problems+="conflict for $($var.key)" }
            $seen+=$var.key
        }
        if (!$problems.Count) { break }
        $stage="review ($($vars.Count) variables, $($files.Count) files) "+(($problems | Sort-Object -Unique) -join ', ')
        Write-DeploymentStatus "Waiting for settings $stage. No values displayed."
        Start-Sleep -Seconds 20
    }
    if ($problems.Count) { throw 'Unexpected existing settings' }
    $stage='trusted certificate'
    if (!$files.Count) {
        $null=Invoke-ProviderApi "/services/$serviceId/secret-files/prod-ca-2021.crt" @{content=$ca} Put
    }
    $stage='backend configuration'
    if (!$vars.Count) {
        $body=@($settings.GetEnumerator() | ForEach-Object { @{key=$_.Key;value=$_.Value} })
        $null=Invoke-ProviderApi "/services/$serviceId/env-vars" $body Put
    } else {
        foreach ($key in $settings.Keys) {
            if ($key -cnotin $seen) {
                $stage="backend configuration $key"
                $null=Invoke-ProviderApi "/services/$serviceId/env-vars/$key" @{value=$settings[$key]} Put
            }
        }
    }
    $var=$vars=$files=$settings=$body=$state=$null
    $stage='verified revision deployment'
    Write-DeploymentStatus 'Render Free settings verified. Deploying the approved revision.'
    $started=Invoke-ProviderApi "/services/$serviceId/deploys" @{commitId=$revision;clearCache='do_not_clear'}
    $deployId=$started.id
    if ($deployId -cnotmatch '^dep-[a-z0-9]+$') { throw 'Missing deployment' }
    $stage='Render build and health'
    for ($i=0;$i -lt 120;$i++) {
        $deploy=Invoke-ProviderApi "/services/$serviceId/deploys/$deployId"
        if ($deploy.id -cne $deployId -or $deploy.commit.id -cne $revision) { throw 'Revision mismatch' }
        if ($deploy.status -ceq 'live') { break }
        if ($deploy.status -match 'failed|canceled|deactivated') {
            $stage='unsuccessful Render deployment'
            try {
                $logs=(Invoke-ProviderApi "/logs?ownerId=$owner&resource=$serviceId&limit=100").logs.message -join ' '
                $signals=@('OutOfMemory','memory limit','port scan','Dockerfile','BUILD FAILURE','connection refused',
                    'SSLHandshake','certificate','Flyway','PSQLException','UnknownHost','permission denied','timeout',
                    'unable to access','authentication failed','HikariPool','health check failed','exit code')
                $stage+=' (recent log indicators '+(($signals | Where-Object { $logs -match $_ }) -join ', ')+')'
                $logs=$null
            } catch { $stage+=' (log lookup unavailable)' }
            throw 'Deployment stopped'
        }
        if ($deploy.status -cnotmatch '^[a-z_]{1,40}$') { throw 'Unknown status' }
        Write-DeploymentStatus "Free Singapore service verified. Render status $($deploy.status)."
        Start-Sleep -Seconds 12
    }
    if ($deploy.status -cne 'live') { throw 'Timed out' }
    Set-Content -LiteralPath "$checks/render-live.json" -Value (@{origin=$details.url;sha=$revision} | ConvertTo-Json -Compress)
    Write-DeploymentStatus "Render Free live at $($details.url) for $revision."
} catch {
    $stage+=" at operator line $($_.InvocationInfo.ScriptLineNumber)"
    Write-DeploymentFailure $_
    exit 1
} finally {
    $token=$vars=$files=$body=$settings=$state=$null
    $auth.Clear()
}
