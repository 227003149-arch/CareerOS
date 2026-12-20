#Requires -Version 7.4
# Assemble the static deployment in memory. No Vercel CLI, account or network required.
param([Parameter(Mandatory)][ValidatePattern('^https://careeros-[a-z0-9-]+[.]onrender[.]com$')][string]$Origin)
$ErrorActionPreference='Stop'
$dist=(Resolve-Path "$PSScriptRoot/../../frontend/dist").Path
$headers=@(
    @{key='X-Frame-Options';value='DENY'}
    @{key='X-Content-Type-Options';value='nosniff'}
    @{key='Referrer-Policy';value='no-referrer'}
    @{key='X-Robots-Tag';value='noindex, nofollow'}
    @{key='Cache-Control';value='no-store'}
    @{key='Permissions-Policy';value='camera=(), microphone=(), geolocation=(), payment=()'}
    @{key='Content-Security-Policy';value="default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; font-src 'self'; script-src 'self'; connect-src 'self'"}
)
$config=@{
    framework=$null
    headers=@(@{source='/(.*)';headers=$headers})
    rewrites=@(
        @{source='/api/v1/:path*';destination="$Origin/api/v1/:path*"}
        @{source='/actuator/health';destination="$Origin/actuator/health"}
        @{source='/((?!api/|actuator/|assets/|v3/|swagger-ui/).*)';destination='/index.html'}
    )
}
$files=@(foreach ($item in Get-ChildItem -LiteralPath $dist -Recurse -File -Force) {
    $path=[IO.Path]::GetRelativePath($dist,$item.FullName).Replace('\','/')
    if ($item.LinkType -or $path -cnotmatch '^(index[.]html|(summit|horizon)[.]svg|assets/[A-Za-z0-9_-]+[.](js|css))$') {
        throw 'Unexpected frontend artifact'
    }
    $content=[IO.File]::ReadAllText($item.FullName)
    if ($content -match 'sb_secret_|xkeysib-|SUPABASE_SECRET_KEY|postgresql://|BEGIN PRIVATE KEY|DB_PASSWORD|sbp_[A-Za-z0-9]{25,}') {
        throw 'Inspect private data in the demo build'
    }
    @{file=$path;data=[Convert]::ToBase64String([IO.File]::ReadAllBytes($item.FullName));encoding='base64'}
})
if ($files.file -cnotcontains 'index.html' -or
    !(Get-ChildItem "$dist/assets/index-*.js" | Select-String -SimpleMatch 'This demo is for existing test accounts only' -Quiet)) {
    throw 'Build frontend with npm run build -- --mode demo'
}
$files+=@{file='vercel.json';data=($config | ConvertTo-Json -Depth 8 -Compress);encoding='utf-8'}
return $files
