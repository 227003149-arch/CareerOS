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
    if (!$Simulate) {
        Write-CheckStatus 'Waiting for private Brevo input'
        $headers['api-key']=(Read-Host 'Brevo Free API key (masked, one run only)' -MaskInput).Trim()
        if (!$headers['api-key']) { throw 'Empty input' }
    }
    $account=Invoke-BrevoCheck $headers 'account'
    $stage='Free plan eligibility'
    if (!($account.plan | Where-Object type -eq 'free') -or ($account.plan | Where-Object type -in 'payAsYouGo','subscription') -or
        ($account.planVerticals | Where-Object { $_.status -eq 'active' -and $_.planType -ne 'free' })) { throw 'Free plan required' }
    $stage='verified sender selection'
    $senders=@((Invoke-BrevoCheck $headers 'senders').senders | Where-Object active -eq $true)
    if ($senders.Count -gt 1) {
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
    Write-CheckStatus "Stopped at $stage. Check the Free account and sender privately."
    exit 1
} finally {
    $headers.Clear()
    $account=$null
    $senders=$null
    $result=$null
}
