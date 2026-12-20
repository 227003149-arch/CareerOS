#Requires -Version 7.4
# Run interactively. No token in arguments, files, environment, status or logs.
param([switch]$Simulate)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$dir=(New-Item -ItemType Directory -Force "$root/.local/checks").FullName
function Write-CheckStatus([string]$Status) {
    if (!$Simulate) { Set-Content -LiteralPath "$dir/brevo-status.txt" -Value $Status -Encoding ascii }
    Write-Output $Status
}
function New-SandboxMessage([long]$Sender,[ValidateSet('verify','reset','email')]$Purpose) {
    $subject=@{verify='Verify your CareerOS account';reset='Reset your CareerOS password';email='Confirm your new CareerOS email'}
    return @{
        sender=@{id=$Sender}
        to=@(@{email='careeros-check@example.invalid'})
        subject=$subject[$Purpose]
        textContent='Synthetic verification example. This is not a valid sign-in code.'
        headers=@{'X-Sib-Sandbox'='drop'}
    }
}
function Invoke-BrevoCheck([hashtable]$Headers,[string]$Endpoint,[hashtable]$Message) {
    $options=@{
        Uri="https://api.brevo.com/v3/$Endpoint"
        Headers=$Headers
        NoProxy=$true
        MaximumRedirection=0
        TimeoutSec=20
        ErrorAction='Stop'
        Verbose=$false
        Debug=$false
    }
    if ($Message) {
        if ($Message.headers.'X-Sib-Sandbox' -cne 'drop' -or $Message.to.Count -ne 1 -or
            $Message.to[0].email -cne 'careeros-check@example.invalid' -or $Endpoint -cne 'smtp/email') {
            throw 'Unsafe sandbox request'
        }
        $options.Method='Post'
        $options.ContentType='application/json'
        $options.Body=$Message | ConvertTo-Json -Depth 5 -Compress
    } elseif ($Endpoint -cnotin 'account','senders') { throw 'Unexpected endpoint' }
    if ($Simulate) {
        if ($Endpoint -eq 'account') { return @{plan=@(@{type='free'})} }
        if ($Endpoint -eq 'senders') { return @{senders=@(@{active=$true;id=1})} }
        if (!$options.Body) { throw 'Missing sandbox payload' }
        return @{messageId='synthetic'}
    }
    $response=Invoke-WebRequest @options
    if ($response.StatusCode -ne ($Message ? 201 : 200)) { throw 'Unexpected response' }
    return $response.Content | ConvertFrom-Json
}
$headers=@{accept='application/json'}
$stage='authentication'
try {
    if ($Simulate) {
        $account=Invoke-BrevoCheck $headers 'account'
    } else {
        Write-CheckStatus 'Waiting for private Brevo input'
        Write-Host 'CareerOS | Brevo Free sandbox only. Paste the full API key, not an SMTP key or key name.'
        for ($attempt=1; $attempt -le 3; $attempt++) {
            $headers['api-key']=(Read-Host 'Brevo API key (masked, never saved). Press Enter with no key to cancel' -MaskInput).Trim()
            if (!$headers['api-key']) {
                Write-CheckStatus 'Canceled before authenticating. No sandbox requests made.'
                exit 1
            }
            if ($headers['api-key'] -match '[^\x21-\x7E]') {
                $headers.Remove('api-key')
                Write-CheckStatus 'Invalid input characters. Waiting for a clean API key.'
                continue
            }
            try {
                $account=Invoke-BrevoCheck $headers 'account'
                break
            } catch {
                $headers.Remove('api-key')
                if ($_.Exception.Response.StatusCode.value__ -ne 401 -or $attempt -eq 3) { throw }
                Write-CheckStatus 'Brevo returned HTTP 401. Waiting for private API key input. Check key and API access settings.'
            }
        }
        if (!$account) { throw 'No account response' }
        Write-CheckStatus 'Brevo authenticated. Checking Free eligibility and sender.'
    }
    $stage='Free plan eligibility'
    if (!($account.plan | Where-Object type -eq 'free') -or ($account.plan | Where-Object type -in 'payAsYouGo','subscription') -or
        ($account.planVerticals | Where-Object { $_.status -eq 'active' -and $_.planType -ne 'free' })) { throw 'Free plan required' }
    $stage='verified sender selection'
    $senders=@((Invoke-BrevoCheck $headers 'senders').senders | Where-Object active -eq $true)
    if ($senders.Count -gt 1) {
        Write-CheckStatus 'Waiting for private sender selection in the Brevo prompt.'
        $choice=Read-Host 'Multiple active senders. Enter the intended sender ID'
        $senders=@($senders | Where-Object id -eq $choice)
    }
    if ($senders.Count -ne 1 -or [long]$senders[0].id -lt 1) { throw 'No unique active sender' }
    foreach ($purpose in 'verify','reset','email') {
        $stage="sandbox $purpose"
        $result=Invoke-BrevoCheck $headers 'smtp/email' (New-SandboxMessage $senders[0].id $purpose)
        if (!$result.messageId) { throw 'Missing sandbox confirmation' }
        if (!$Simulate) { Start-Sleep -Seconds 1 }
    }
    if ($Simulate) { Write-CheckStatus 'Passed local simulation only. No network requests.' }
    else { Write-CheckStatus 'Brevo Free verified. Three sandbox validations passed. No real delivery.' }
} catch {
    # Record only the stage and numeric status. Response bodies can include private account details.
    $status=$_.Exception.Response.StatusCode.value__
    $detail=if ($status) { " HTTP $([int]$status)." }
        elseif ($_.Exception -is [System.Net.Http.HttpRequestException]) { ' Network or TLS failure.' }
        elseif ($_.Exception -is [System.OperationCanceledException]) { ' Request timed out.' }
        else { '' }
    Write-CheckStatus "Stopped at $stage.$detail Check the Free account and sender privately."
    exit 1
} finally {
    $headers.Clear()
    $account=$null
    $senders=$null
    $result=$null
}
exit 0
