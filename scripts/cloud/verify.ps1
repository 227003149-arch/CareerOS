#Requires -Version 7.4
# Explicit operator check after provision.ps1 and a local build. Never part of CI.
$ErrorActionPreference='Stop'
$root=Split-Path (Split-Path $PSScriptRoot)
$state=Import-Clixml -LiteralPath "$env:LOCALAPPDATA/CareerOS/m12-mumbai.xml"
if (!$state.key -or !$state.password -or !$state.ref -or !$state.host) { throw 'Private setup is incomplete.' }
$report=Get-Item "$root/backend/target/surefire-reports/TEST-com.careeros.SecurityTests.xml"
$xml=([xml](Get-Content $report -Raw)).testsuite
$cp=($xml.properties.property | Where-Object name -eq 'java.class.path').value
if (!$cp -or !(Test-Path "$root/backend/target/test-classes/com/careeros/resume/CloudProbe.class")) {
    throw 'Run Maven clean verify before the manual smoke check.'
}
$ca=Get-Item -LiteralPath "$root/.local/checks/prod-ca-2021.crt"
$pem=[IO.File]::ReadAllText($ca.FullName)
$cert=[Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem($pem)
if ($cert.GetCertHashString('SHA256') -cne '807025AD50D4ED219D2C9C7D299C004F824EB00CF7F65AFEF607D07B72E6CAFA' -or
    ($pem -replace '\s','') -cne ($cert.ExportCertificatePem() -replace '\s','')) {
    throw 'Unexpected database CA. Review the provider certificate before continuing.'
}
$process=[Diagnostics.ProcessStartInfo]::new('java')
$process.UseShellExecute=$false
$process.CreateNoWindow=$true
$process.WorkingDirectory="$root/backend"
$process.RedirectStandardOutput=$true
$process.RedirectStandardError=$true
$process.ArgumentList.Add('-cp')
$process.ArgumentList.Add($cp)
$process.ArgumentList.Add('com.careeros.resume.CloudProbe')
$process.Environment['SUPABASE_CA_FILE']=$ca.FullName
$process.Environment['SUPABASE_PROJECT_REF']=$state.ref
$process.Environment['SUPABASE_POOLER_HOST']=$state.host
$process.Environment['SUPABASE_SECRET_KEY']=[Net.NetworkCredential]::new('', $state.key).Password
$process.Environment['DB_PASSWORD']=[Net.NetworkCredential]::new('', $state.password).Password
$process.Environment['CAREEROS_PROBE']='authorized-m12'
$child=[Diagnostics.Process]::Start($process)
$process.Environment.Clear()
$child.BeginOutputReadLine()
$child.BeginErrorReadLine()
$child.WaitForExit()
$stages=@{10='configuration';11='verified TLS connection';12='schema, role and vector';13='Flyway migration or validation'
    14='private bucket settings';15='synthetic PDF upload';16='private byte comparison';17='anonymous denial';18='synthetic object cleanup'
    19='Spring production profile startup';20='loopback health, migration state and anonymous access controls'}
if ($child.ExitCode) {
    $stage=$stages[$child.ExitCode] ?? 'Java probe startup'
    throw "Cloud verification stopped at $stage. Review privately."
}
Write-Output 'Verified session TLS, restricted schema, pgvector, ten migrations, loopback production health and access controls, private PDF round trip, anonymous denial and fixture cleanup.'
