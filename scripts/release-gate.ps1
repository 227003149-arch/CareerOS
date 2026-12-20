# Only a successful run on the current main commit can hand off a revision.
# This script does not connect to a deployment provider.
param(
    [string]$Event, [string]$Ref, [string]$Regression, [string]$Images,
    [string]$Tested, [string]$Current, [string]$Checkout
)
if ($Event -cnotin 'push','workflow_dispatch' -or $Ref -cne 'refs/heads/main') {
    throw 'Only main pushes and manual main runs can qualify.'
}
if ($Regression -cne 'success' -or $Images -cne 'success') {
    throw 'All required jobs must succeed.'
}
if ($Tested -cnotmatch '\A[0-9a-f]{40}\z' -or $Tested -cne $Current -or $Tested -cne $Checkout) {
    throw 'Missing, stale or mismatched revision.'
}
Write-Output $Tested
