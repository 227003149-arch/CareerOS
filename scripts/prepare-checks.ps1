# Anonymous public downloads for Windows and Linux x64. No account, system install or upload.
#Requires -Version 7.4
$ErrorActionPreference='Stop'
$cache=Join-Path (Split-Path $PSScriptRoot) '.local/checks'
New-Item -ItemType Directory -Force $cache | Out-Null
function Get-CheckedTool($url,$name,$digest) {
    $path=Join-Path $cache $name
    if ((Test-Path $path) -and (Get-FileHash $path).Hash -eq $digest) { return }
    Invoke-WebRequest -NoProxy -Uri $url -OutFile "$path.part" -TimeoutSec 240
    if ((Get-FileHash "$path.part").Hash -ne $digest) { throw "Checksum mismatch for $name" }
    [IO.File]::Move("$path.part",$path,$true)
}
$ProgressPreference='SilentlyContinue'
if ($IsLinux) {
    Get-CheckedTool 'https://github.com/google/osv-scanner/releases/download/v2.8.0/osv-scanner_linux_amd64' 'osv-scanner' '8ef2f8645e489d8801cfa658c6e7baca2a51e8972170a09e80bedd4ccb768494'
    Get-CheckedTool 'https://github.com/gitleaks/gitleaks/releases/download/v8.30.1/gitleaks_8.30.1_linux_x64.tar.gz' 'gitleaks.tar.gz' '551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb'
    New-Item -ItemType Directory -Force "$cache/gitleaks" | Out-Null
    tar -xzf "$cache/gitleaks.tar.gz" -C "$cache/gitleaks" gitleaks
    if ($LASTEXITCODE) { throw 'Gitleaks extraction failed' }
    chmod 700 "$cache/osv-scanner" "$cache/gitleaks/gitleaks"
    if ($LASTEXITCODE) { throw 'Scanner permissions failed' }
} elseif ($IsWindows) {
    Get-CheckedTool 'https://github.com/google/osv-scanner/releases/download/v2.8.0/osv-scanner_windows_amd64.exe' 'osv-scanner.exe' 'ab2fb619a98d3288f99d275e4076054abf70d0acdc79b27a88c083533d2aed47'
    Get-CheckedTool 'https://github.com/gitleaks/gitleaks/releases/download/v8.30.1/gitleaks_8.30.1_windows_x64.zip' 'gitleaks.zip' 'd29144deff3a68aa93ced33dddf84b7fdc26070add4aa0f4513094c8332afc4e'
    Expand-Archive -LiteralPath "$cache/gitleaks.zip" -DestinationPath "$cache/gitleaks" -Force
} else { throw 'Checks require Linux or Windows x64' }
Write-Output 'Verified local scanner downloads.'
foreach ($ecosystem in 'Maven','npm') {
    $folder=Join-Path $cache "osv-scalibr/$ecosystem"
    New-Item -ItemType Directory -Force $folder | Out-Null
    $target=Join-Path $folder 'all.zip'
    $response=Invoke-WebRequest -NoProxy -Uri "https://storage.googleapis.com/osv-vulnerabilities/$ecosystem/all.zip" -OutFile "$target.part" -PassThru -TimeoutSec 600
    $modified=[DateTimeOffset]::Parse($response.Headers['Last-Modified'][0])
    if ($modified -lt [DateTimeOffset]::UtcNow.AddDays(-3)) { throw "Stale $ecosystem advisories" }
    if ((Get-Item "$target.part").Length -ne [long]$response.Headers['Content-Length'][0]) { throw "Incomplete $ecosystem download" }
    $zip=[IO.Compression.ZipFile]::OpenRead("$target.part")
    try {
        if (!$zip.Entries.Count) { throw "Empty $ecosystem download" }
        Write-Output "$ecosystem - $($zip.Entries.Count) entries as of $($modified.UtcDateTime.ToString('u'))"
    } finally { $zip.Dispose() }
    [IO.File]::SetLastWriteTimeUtc("$target.part",$modified.UtcDateTime)
    [IO.File]::Move("$target.part",$target,$true)
}
