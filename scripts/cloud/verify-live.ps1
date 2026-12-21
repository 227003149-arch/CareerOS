#Requires -Version 7.4
param([switch]$CompileOnly)
. "$PSScriptRoot/release.ps1"
$testReport=Get-Item "$root/backend/target/surefire-reports/TEST-com.careeros.SecurityTests.xml"
$xml=([xml](Get-Content $testReport -Raw)).testsuite
$cp=($xml.properties.property | Where-Object name -eq 'java.class.path').value
if (!$cp) { throw 'Run local verification first' }
$classes=(New-Item -ItemType Directory -Force "$root/backend/target/m13").FullName
& javac -proc:none --release 21 -cp $cp -d $classes "$PSScriptRoot/DeploymentProbe.java"
if ($LASTEXITCODE) { throw 'Operator probe compilation failed' }
& node --check "$PSScriptRoot/journey.mjs"
if ($LASTEXITCODE) { throw 'Browser scenario syntax failed' }
if ($CompileOnly) { Write-Output 'Manual test harness compiled.'; return }
Assert-Release
$api=Get-Content "$checks/render-live.json" -Raw | ConvertFrom-Json
$ui=Get-Content "$checks/vercel-live.json" -Raw | ConvertFrom-Json
if ($api.sha -cnotmatch '^[0-9a-f]{40}$' -or $api.sha -cne $ui.sha -or
    $api.origin -cnotmatch '^https://careeros-[a-z0-9-]+[.]onrender[.]com$' -or
    $ui.origin -cnotmatch '^https://careeros-[a-z0-9-]+[.]vercel[.]app$') { throw 'Review demo destinations' }
# A verification record may follow a release. Only the probe can accept this case.
# Keep both publishing gates tied to the exact current private main commit.
if ($api.sha -cne $revision) {
    git merge-base --is-ancestor $api.sha $revision
    if ($LASTEXITCODE) { throw 'The deployment must be an ancestor of verified main' }
    $changed=git diff --name-only $api.sha $revision
    if ($LASTEXITCODE -or @($changed | Where-Object {
        $_ -cnotmatch '^([A-Z_]+[.]md|docs/[^/]+[.]md|scripts/cloud/((render|render-policy|release|vercel|test-release|verify-live)[.]ps1|DeploymentProbe[.]java|journey[.]mjs))$'
    }).Count) { throw 'Release inputs changed. Verify the newly deployed revision.' }
    $verified=gh run list --repo $slug --workflow ci.yml --branch main --commit $api.sha --limit 1 --json conclusion --jq '.[0].conclusion' 2>$null
    if ($LASTEXITCODE -or $verified -cne 'success') { throw 'Deployed release CI not verified' }
}
$ca=Get-Item "$checks/prod-ca-2021.crt"
$pem=[IO.File]::ReadAllText($ca.FullName)
$cert=[Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem($pem)
if ($cert.GetCertHashString('SHA256') -cne '807025AD50D4ED219D2C9C7D299C004F824EB00CF7F65AFEF607D07B72E6CAFA' -or
    ($pem -replace '\s','') -cne ($cert.ExportCertificatePem() -replace '\s','')) { throw 'Unexpected CA' }
$state=Import-Clixml -LiteralPath "$env:LOCALAPPDATA/CareerOS/m12-mumbai.xml"
$process=[Diagnostics.ProcessStartInfo]::new('java')
$process.UseShellExecute=$false
$process.CreateNoWindow=$true
$process.RedirectStandardOutput=$true
$process.RedirectStandardError=$true
$process.WorkingDirectory=$root
$process.ArgumentList.Add('-cp')
$process.ArgumentList.Add("$classes;$cp")
$process.ArgumentList.Add('DeploymentProbe')
$process.Environment['SUPABASE_CA_FILE']=$ca.FullName
$process.Environment['SUPABASE_PROJECT_REF']=$state.ref
$process.Environment['SUPABASE_POOLER_HOST']=$state.host
$process.Environment['SUPABASE_SECRET_KEY']=[Net.NetworkCredential]::new('', $state.key).Password
$process.Environment['DB_PASSWORD']=[Net.NetworkCredential]::new('', $state.password).Password
$process.Environment['CAREEROS_PROBE']='approved-m13'
$child=[Diagnostics.Process]::Start($process)
$process.Environment.Clear()
$child.BeginErrorReadLine()
while ($null -ne ($line=$child.StandardOutput.ReadLine())) {
    if ($line -match '^(Public demo home|Health, CORS|Edge login|Logout invalidated|Live check stopped|Synthetic user removed)') { Write-Output $line }
}
$child.WaitForExit()
if ($child.ExitCode) { throw 'Hosted synthetic check incomplete. Check cleanup before retrying.' }
