#Requires -Version 7.4
$ErrorActionPreference='Stop'
# Exit 1 means a completed scan with findings. Inspect it before failing.
$PSNativeCommandUseErrorActionPreference=$false
$root=Split-Path $PSScriptRoot
$cache=Join-Path $root '.local/checks'
$target=Join-Path $root 'backend/target'
if ($IsWindows) {
    $scanner=Join-Path $cache 'osv-scanner.exe'
    $digest='ab2fb619a98d3288f99d275e4076054abf70d0acdc79b27a88c083533d2aed47'
} else {
    $scanner=Join-Path $cache 'osv-scanner'
    $digest='8ef2f8645e489d8801cfa658c6e7baca2a51e8972170a09e80bedd4ccb768494'
}
if ((Get-FileHash $scanner).Hash -ne $digest) { throw 'OSV-Scanner verification failed' }
foreach ($ecosystem in 'Maven','npm') {
    $snapshot=Get-Item "$cache/osv-scalibr/$ecosystem/all.zip"
    if ($snapshot.LastWriteTimeUtc -lt [DateTime]::UtcNow.AddDays(-3)) { throw "Refresh $ecosystem advisories with prepare-checks.ps1" }
}

# Inventory the actual resolved Surefire classpath, including runtime and test transitives.
$report=[xml](Get-Content "$target/surefire-reports/TEST-com.careeros.SecurityTests.xml" -Raw)
$classpath=($report.testsuite.properties.property | Where-Object name -eq 'java.class.path').value
$repo=($report.testsuite.properties.property | Where-Object name -eq 'localRepository').value
if (!$repo) { $repo=Join-Path $HOME '.m2/repository' }
$jarNames=[Collections.Generic.HashSet[string]]::new()
$components=foreach ($jar in $classpath.Split([IO.Path]::PathSeparator)) {
    if (!$jar.EndsWith('.jar')) { continue }
    $parts=[IO.Path]::GetRelativePath($repo,$jar).Replace('\','/').Split('/')
    if ($parts.Length -lt 4 -or $parts[0] -eq '..') { throw 'Unrecognized jar location on the Maven classpath' }
    $group=$parts[0..($parts.Length-4)] -join '.'
    $artifact=$parts[-3]
    $version=$parts[-2]
    if (!$parts[-1].StartsWith("$artifact-$version")) { throw 'Unrecognized artifact name' }
    [void]$jarNames.Add($parts[-1])
    @{type='library';group=$group;name=$artifact;version=$version;purl="pkg:maven/$group/$artifact@$version"}
}
if (!$components.Count) { throw 'No resolved Maven dependencies' }
# Boot's packaging step adds launcher classes and a tools JAR outside the test classpath.
$build=@(Get-ChildItem $target -Filter 'careeros-*.jar' -File)
if ($build.Count -ne 1) { throw 'Expected one executable application JAR' }
$archive=[IO.Compression.ZipFile]::OpenRead($build[0].FullName)
try {
    $reader=[IO.StreamReader]::new($archive.GetEntry('META-INF/MANIFEST.MF').Open())
    try { $manifest=$reader.ReadToEnd() } finally { $reader.Dispose() }
    if ($manifest -notmatch '(?m)^Spring-Boot-Version: (\d+\.\d+\.\d+)\r?$') { throw 'Unknown Spring Boot packaging version' }
    $boot=$Matches[1]
    $libs=@($archive.Entries | Where-Object FullName -like 'BOOT-INF/lib/*.jar')
    if (!$libs.Count -or !$archive.GetEntry('org/springframework/boot/loader/launch/JarLauncher.class')) {
        throw 'Incomplete Spring Boot archive'
    }
    $extra=@('spring-boot-loader')
    foreach ($lib in $libs) {
        if ($jarNames.Contains($lib.Name)) { continue }
        if ($lib.Name -ne "spring-boot-jarmode-tools-$boot.jar") { throw 'Unaccounted packaged dependency' }
        $extra+='spring-boot-jarmode-tools'
    }
    foreach ($name in $extra) {
        $components+=@{type='library';group='org.springframework.boot';name=$name;version=$boot;purl="pkg:maven/org.springframework.boot/$name@$boot"}
    }
    Write-Output "Verified $($libs.Count) packaged libraries and Spring Boot launcher."
} finally { $archive.Dispose() }
$sbom=Join-Path $target 'bom.cdx.json'
@{bomFormat='CycloneDX';specVersion='1.5';version=1;components=@($components)} |
    ConvertTo-Json -Depth 5 | Set-Content $sbom -Encoding utf8
$lock=Join-Path $root 'frontend/package-lock.json'
$packages=(Get-Content $lock -Raw | ConvertFrom-Json -AsHashtable).packages
foreach ($key in $packages.Keys) {
    if (!$key) { continue }
    $item=$packages[$key]
    # npm records bundled children without a separate tarball or digest.
    $parent=$key -replace '/node_modules/[^/]+(?:/[^/]+)?$',''
    if ($item.inBundle -and $item.version -and !$item.resolved -and $parent -ne $key -and $packages[$parent].integrity -cmatch '^sha512-') { continue }
    if ($item.resolved -cnotmatch '^https://registry\.npmjs\.org/' -or $item.integrity -cnotmatch '^sha512-' -or !$item.version) {
        throw 'Unexpected npm dependency source, integrity or version'
    }
}
$out=Join-Path $target 'advisories.json'
$old=$env:OSV_SCANNER_LOCAL_DB_CACHE_DIRECTORY
try {
    $env:OSV_SCANNER_LOCAL_DB_CACHE_DIRECTORY=$cache
    & $scanner scan source --offline --all-packages --format json --output-file $out --lockfile $lock $sbom
    $code=$LASTEXITCODE
} finally { $env:OSV_SCANNER_LOCAL_DB_CACHE_DIRECTORY=$old }
if ($code -notin 0,1) { throw "OSV-Scanner failed with code $code" }
$results=(Get-Content $out -Raw | ConvertFrom-Json -Depth 100).results.packages
foreach ($ecosystem in 'Maven','npm') {
    $checked=@($results | Where-Object { $_.package.ecosystem -eq $ecosystem })
    if (!$checked.Count) { throw "Missing $ecosystem audit results" }
    $expected=if ($ecosystem -eq 'Maven') {
        $components | ForEach-Object { "$($_.group):$($_.name)@$($_.version)" }
    } else {
        $packages.GetEnumerator() | Where-Object Key | ForEach-Object { ($_.Key -replace '^.*node_modules/','')+'@'+$_.Value.version }
    }
    $actual=$checked.package | ForEach-Object { "$($_.name)@$($_.version)" }
    if (Compare-Object ($expected | Sort-Object -Unique -CaseSensitive) ($actual | Sort-Object -Unique -CaseSensitive) -CaseSensitive) {
        throw "Incomplete $ecosystem advisory coverage"
    }
    Write-Output "$ecosystem packages checked: $($checked.Count)"
}
foreach ($finding in $results) {
    if ($finding.vulnerabilities.Count) {
        Write-Output "$($finding.package.name) $($finding.package.version) - $($finding.vulnerabilities.id -join ', ')"
    }
}
if ($code -ne 0 -or ($results | Where-Object { $_.vulnerabilities.Count })) { throw 'Review dependency findings in backend/target/advisories.json' }
Write-Output 'No matching advisories.'
