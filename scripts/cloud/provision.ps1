#Requires -Version 7.4
# Run in a fresh Windows PowerShell 7 process. Only SecureString fields hold project credentials.
$ErrorActionPreference='Stop'
if (!$IsWindows) { throw 'Requires Windows user-bound encryption.' }
$ProgressPreference='SilentlyContinue'
$VerbosePreference='SilentlyContinue'
$DebugPreference='SilentlyContinue'
$dir=(New-Item -ItemType Directory -Force "$env:LOCALAPPDATA/CareerOS").FullName
$file=Join-Path $dir 'm12-mumbai.xml'
$root=Split-Path (Split-Path $PSScriptRoot)
$checks=(New-Item -ItemType Directory -Force "$root/.local/checks").FullName
function Write-SafeStatus([string]$Status) {
    Set-Content "$checks/supabase-status.txt" $Status -Encoding ascii
    Write-Output $Status
}
function Save-ProjectState {
    $state | Export-Clixml -LiteralPath "$file.part"
    [IO.File]::Move("$file.part",$file,$true)
}
function Invoke-Management([string]$Path,[string]$Method='Get',$Body=$null) {
    $params=@{Uri="https://api.supabase.com/v1/$Path";Headers=$headers;Method=$Method
        MaximumRedirection=0;NoProxy=$true;TimeoutSec=60;ContentType='application/json'}
    if ($Body) { $params.Body=($Body | ConvertTo-Json -Compress -Depth 8) }
    Invoke-RestMethod @params
}
function Confirm-Free {
    $org=Invoke-Management "organizations/$slug"
    if ($org.plan -cne 'free' -or $org.id -cne $organization.id) { throw 'Plan check' }
}
$stage='private input'
$headers=@{}
try {
    Write-SafeStatus 'Waiting for private Supabase input'
    $token=(Read-Host 'Temporary Supabase access token (masked, never saved)' -MaskInput).Trim()
    if (!$token -or $token -match '\s') { throw 'Missing token' }
    $headers.Authorization="Bearer $token"
    $token=$null
    $stage='Free organization check'
    $organizations=@(Invoke-Management 'organizations' | ForEach-Object { $_ })
    if ($organizations.Count -gt 1) {
        $selected=Read-Host 'Enter your intended Free organization slug from the dashboard'
        $organizations=@($organizations | Where-Object slug -eq $selected)
    }
    if ($organizations.Count -ne 1) { throw 'Select one organization' }
    $organization=$organizations[0]
    $slug=$organization.slug
    if ($slug -cnotmatch '^[a-z0-9-]+$') { throw 'Organization identifier' }
    Confirm-Free
    $state=if (Test-Path -LiteralPath $file) { Import-Clixml -LiteralPath $file } else { @{org=$slug} }
    if ($state.org -cne $slug) { throw 'Organization differs' }
    if (!$state.ref) {
        $stage='existing project and quota check'
        $projects=@(Invoke-Management 'projects' | ForEach-Object { $_ })
        if (($projects | Where-Object name -eq 'CareerOS') -or
            @($projects | Where-Object { $_.organization_slug -eq $slug -and $_.status -notin 'INACTIVE','REMOVED' }).Count -ge 2) {
            throw 'Existing project or quota'
        }
        $stage='Mumbai Free project creation'
        Write-SafeStatus 'Free plan confirmed. Creating dedicated Mumbai project.'
        $password=[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
        $state.admin=ConvertTo-SecureString $password -AsPlainText -Force
        Save-ProjectState
        $created=Invoke-Management 'projects' 'Post' @{
            name='CareerOS';organization_slug=$slug;db_pass=$password
            region_selection=@{type='specific';code='ap-south-1'}
            data_api_revoke_default_privileges=$true
        }
        $password=$null
        $state.ref=$created.ref ?? $created.id
        Save-ProjectState
    }
    $ref=$state.ref
    $stage='project readiness'
    if ($ref -cnotmatch '^[a-z]{20}$') { throw 'Unexpected reference' }
    Write-SafeStatus 'Checking the dedicated Mumbai project'
    for ($n=0;$n -lt 60;$n++) {
        $project=Invoke-Management "projects/$ref"
        if ($project.name -cne 'CareerOS' -or $project.organization_id -cne $organization.id -or
            $project.region -cne 'ap-south-1') { throw 'Unexpected project' }
        if ($project.status -eq 'ACTIVE_HEALTHY') { break }
        Start-Sleep 6
    }
    if ($project.status -ne 'ACTIVE_HEALTHY') { throw 'Project unavailable' }
    Confirm-Free
    $stage='TLS enforcement'
    $ssl=Invoke-Management "projects/$ref/ssl-enforcement"
    if (!$ssl.currentConfig.database) {
        $null=Invoke-Management "projects/$ref/ssl-enforcement" 'Put' @{requestedConfig=@{database=$true}}
        Start-Sleep 8
        $ssl=Invoke-Management "projects/$ref/ssl-enforcement"
    }
    if (!$ssl.currentConfig.database -or $ssl.appliedSuccessfully -eq $false) { throw 'TLS enforcement pending' }
    $stage='IPv4 shared session pooler'
    $poolers=Invoke-Management "projects/$ref/config/database/pooler"
    $match=[regex]::Match(($poolers | ConvertTo-Json -Depth 5 -Compress),'aws-[0-9]+-ap-south-1[.]pooler[.]supabase[.]com')
    if (!$match.Success) { throw 'Unknown shared endpoint' }
    $state.host=$match.Value
    Save-ProjectState
    $stage='isolated schema and pgvector'
    $sql=Get-Content "$PSScriptRoot/bootstrap.sql" -Raw
    $null=Invoke-Management "projects/$ref/database/query" 'Post' @{query=$sql}
    if (!$state.password) {
        $stage='restricted role credential'
        $sql=Get-Content "$PSScriptRoot/role-password.sql" -Raw
        $credential=Invoke-Management "projects/$ref/database/query" 'Post' @{query=$sql}
        if ($credential[0].value -cnotmatch '^[a-f0-9]{64}$') { throw 'Missing role credential' }
        $state.password=ConvertTo-SecureString $credential[0].value -AsPlainText -Force
        $credential=$null
        Save-ProjectState
    }
    $stage='dedicated server storage key'
    if (!$state.key) {
        $keys=@(Invoke-Management "projects/$ref/api-keys?reveal=false" | ForEach-Object { $_ } |
            Where-Object name -ceq 'careeros_storage')
        if ($keys.Count -gt 1) { throw 'Duplicate dedicated keys' }
        if ($keys.Count -eq 0) {
            $key=Invoke-Management "projects/$ref/api-keys?reveal=true" 'Post' @{name='careeros_storage';type='secret'}
        } else {
            $stage='dedicated key recovery'
            if ($keys[0].type -cne 'secret') { throw 'Wrong key type' }
            $id=[guid]::Parse($keys[0].id)
            $key=Invoke-Management "projects/$ref/api-keys/${id}?reveal=true"
        }
        $stage='dedicated key validation'
        if ($key.name -cne 'careeros_storage' -or $key.type -cne 'secret' -or
            $key.api_key -cnotmatch '^sb_secret_[A-Za-z0-9_-]{20,}$') { throw 'Unexpected secret format' }
        $state.key=ConvertTo-SecureString $key.api_key -AsPlainText -Force
        $key=$null
        Save-ProjectState
    }
    $stage='private PDF bucket'
    $storage=@{apikey=[Net.NetworkCredential]::new('', $state.key).Password}
    $bucket='careeros-resumes'
    $options=@{Uri="https://$ref.supabase.co/storage/v1/bucket";Headers=$storage;NoProxy=$true
        MaximumRedirection=0;TimeoutSec=65;ContentType='application/json'}
    $existing=Invoke-RestMethod @options
    if (!($existing | Where-Object id -eq $bucket)) {
        $body=@{name=$bucket;id=$bucket;public=$false;file_size_limit=2097152;allowed_mime_types=@('application/pdf')}
        try {
            $null=Invoke-RestMethod @options -Method Post -Body ($body | ConvertTo-Json -Compress)
        } catch {
            # An interrupted response can still mean Storage committed the request.
            # Read back the exact bucket before considering another creation attempt.
            if ($_.Exception.Response) { throw }
            Start-Sleep 3
        }
    }
    $options.Uri+="/$bucket"
    $actual=Invoke-RestMethod @options
    if ($actual.id -cne $bucket -or $actual.public -isnot [bool] -or $actual.public -ne $false -or $actual.file_size_limit -ne 2097152 -or
        ($actual.allowed_mime_types -join ',') -cne 'application/pdf') { throw 'Unsafe bucket' }
    Write-SafeStatus 'Supabase Free Mumbai verified. TLS, role, vector and private PDF bucket ready for Flyway.'
} catch {
    $status=$_.Exception.Response.StatusCode.value__
    $detail=if ($status) { " HTTP $status." } else { '' }
    Write-SafeStatus "Stopped at $stage.$detail No paid fallback."
    exit 1
} finally {
    $token=$null
    $headers.Clear()
    if ($storage) { $storage.Clear() }
    $state=$null
    $password=$null
    $credential=$null
    $key=$null
}
