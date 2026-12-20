#Requires -Version 7.4
# Script-scoped doubles keep operator input, HTTP traffic and status files out of these tests.
$ErrorActionPreference='Stop'
function Read-Host($Prompt,[switch]$MaskInput) {
    if (!$MaskInput) { throw 'Unexpected prompt' }
    if ($case -eq 'cancel') { return '' }
    return $fixture
}
function Set-Content($LiteralPath,$Value,$Encoding) {
    if ($LiteralPath -notlike '*/brevo-status.txt') { throw 'Unexpected status path' }
    $observed.status=$Value
}
function Start-Sleep($Seconds) {}
function Invoke-WebRequest {
    [CmdletBinding()]
    param($Uri,$Headers,[switch]$NoProxy,$MaximumRedirection,$TimeoutSec,$Method,$ContentType,$Body)
    if (!$NoProxy -or $MaximumRedirection -ne 0 -or $Headers['api-key'] -cne $fixture) {
        throw 'Unexpected request settings'
    }
    switch -Exact ($Uri) {
        'https://api.brevo.com/v3/account' {
            $observed.accounts++
            if ($case -eq 'denied' -or ($case -eq 'retry' -and $observed.accounts -eq 1)) {
                $response=[Net.Http.HttpResponseMessage]::new([Net.HttpStatusCode]::Unauthorized)
                throw [Microsoft.PowerShell.Commands.HttpResponseException]::new($fixture,$response)
            }
            $plan=if ($case -eq 'paid') {'subscription'} else {'free'}
            $account=@{plan=@(@{type=$plan})}
            if ($case -eq 'mixed') { $account.planVerticals=@(@{status='active';planType='paid'}) }
            return @{StatusCode=200;Content=($account | ConvertTo-Json -Depth 4)}
        }
        'https://api.brevo.com/v3/senders' {
            $observed.senders++
            return @{StatusCode=200;Content=(@{senders=@(@{active=($case -ne 'inactive');id=7})} | ConvertTo-Json -Depth 4)}
        }
        'https://api.brevo.com/v3/smtp/email' {
            $observed.posts++
            $mail=$Body | ConvertFrom-Json
            if ($mail.subject -cne $subjects[$observed.posts-1] -or $Method -cne 'Post' -or $mail.headers.'X-Sib-Sandbox' -cne 'drop' -or
                $mail.to.Count -ne 1 -or $mail.to[0].email -cne 'careeros-check@example.invalid' -or
                $mail.sender.id -ne 7 -or $mail.cc -or $mail.bcc -or $Body.Contains($fixture)) {
                $observed.unsafe=$true
                throw 'Unsafe sandbox request'
            }
            $ack=if ($case -eq 'missing') {'{}'} else {'{"messageId":"synthetic"}'}
            return @{StatusCode=201;Content=$ack}
        }
        default { throw 'Unrecognized endpoint' }
    }
}

$subjects=@('Verify your CareerOS account','Reset your CareerOS password','Confirm your new CareerOS email')
$cases=@{
    cancel=@(0,0,0,'Canceled before authenticating')
    denied=@(3,0,0,'Stopped at authentication. HTTP 401.')
    paid=@(1,0,0,'Stopped at Free plan eligibility.')
    mixed=@(1,0,0,'Stopped at Free plan eligibility.')
    inactive=@(1,1,0,'Stopped at verified sender selection.')
    missing=@(1,1,1,'Stopped at sandbox verify.')
    retry=@(2,1,3,'Brevo Free verified.')
    success=@(1,1,3,'Brevo Free verified.')
}
foreach ($case in $cases.Keys) {
    $fixture=[guid]::NewGuid().ToString()
    $observed=@{accounts=0;senders=0;posts=0;unsafe=$false;status=''}
    $result=(& "$PSScriptRoot/check-brevo.ps1" 6>&1 | Out-String)
    $expected=$cases[$case]
    $expectedExit=if ($case -in 'success','retry') { 0 } else { 1 }
    if ($LASTEXITCODE -ne $expectedExit -or $observed.accounts -ne $expected[0] -or $observed.senders -ne $expected[1] -or
        $observed.posts -ne $expected[2] -or !$observed.status.StartsWith($expected[3]) -or
        $observed.unsafe -or $result.Contains($fixture) -or $observed.status.Contains($fixture)) {
        throw "Brevo policy case failed ($case)"
    }
}
Write-Output "Passed $($cases.Count) offline Brevo policy cases."
# Expected failures set LASTEXITCODE. Return success only after every case matched.
exit 0
