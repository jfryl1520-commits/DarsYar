param(
    [string]$Sdk, [string]$OutDir, [string]$Compiler,
    [ValidateSet('all','x86','x64','arm64','universal')]
    [string]$Architecture='all'
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!$OutDir) { $OutDir=Join-Path $PSScriptRoot 'build' }
New-Item $OutDir -ItemType Directory -Force | Out-Null
$OutDir=(Resolve-Path $OutDir).Path
if (!$Sdk) {
    $Sdk=Join-Path $OutDir 'webview'
    if (!(Test-Path "$Sdk/lib/net462/Microsoft.Web.WebView2.Core.dll")) {
        $v='1.0.2903.40'
        Invoke-WebRequest "https://api.nuget.org/v3-flatcontainer/microsoft.web.webview2/$v/microsoft.web.webview2.$v.nupkg" -OutFile "$OutDir/webview.zip"
        if ((Get-FileHash "$OutDir/webview.zip").Hash -ne 'EF128016DD1E51C59178C827ED5B8AA3322C57AFA8675D930F8109505542AD74') {throw 'WebView2 package mismatch'}
        Expand-Archive "$OutDir/webview.zip" $Sdk -Force
    }
}
if (!$Compiler) {
    $Compiler="$OutDir/toolset/tasks/net472/csc.exe"
    if (!(Test-Path $Compiler)) {
        $v='4.12.0'
        Invoke-WebRequest "https://api.nuget.org/v3-flatcontainer/microsoft.net.compilers.toolset/$v/microsoft.net.compilers.toolset.$v.nupkg" -OutFile "$OutDir/toolset.zip"
        if ((Get-FileHash "$OutDir/toolset.zip").Hash -ne 'FE24EF31A6FFCB7C49383D2FD362763DEE291AD9B9D98CC0C19EF80203B99EBC') {throw 'Roslyn package mismatch'}
        Expand-Archive "$OutDir/toolset.zip" "$OutDir/toolset" -Force
    }
}
$pack=Join-Path $OutDir ("files-"+[guid]::NewGuid())
$site=Join-Path $pack 'ui'
New-Item "$site/assets" -ItemType Directory -Force | Out-Null
Copy-Item 'ui/*' "$site" -Recurse
$res='../app/src/main/res'
$domain=Get-Content '../app/src/main/java/ir/darsyar/domain/Study.kt' -Raw -Encoding UTF8
$special=[regex]::Matches($domain,'(\d+) to\s*"([^"]+)"')
$topics=[regex]::Matches($domain,'Subject\(\s*"[^"]+",\s*"([^"]+)"')
if ($topics.Count -ne 13 -or $special.Count -lt 1) {throw 'Missing topic patterns'}
$rules=@()
foreach($match in $special) {$rules+=,@([int]$match.Groups[1].Value,$match.Groups[2].Value)}
foreach($index in @(12,11,2,3,1,0,9,10,7,8,6,5,4)) {$rules+=,@($index,$topics[$index].Groups[1].Value)}
$patterns=ConvertTo-Json -InputObject $rules -Depth 3 -Compress
[IO.File]::WriteAllText("$site/topics.js",("window.topicRules="+$patterns+";"))
Copy-Item "$res/drawable-nodpi/*.png","$res/font/*.ttf","../app/src/main/assets/OFL.txt" "$site/assets"
Copy-Item "$Sdk/lib/net462/Microsoft.Web.WebView2.Core.dll","$Sdk/lib/net462/Microsoft.Web.WebView2.WinForms.dll","$Sdk/LICENSE.txt","$Sdk/NOTICE.txt" $pack
foreach ($icon in (Get-ChildItem "$res/drawable/nav_*.xml")) {
    [xml]$doc=Get-Content $icon.FullName -Raw
    $svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">'
    foreach ($path in $doc.vector.path) {
        $svg+='<path fill="'+$path.fillColor+'" d="'+$path.pathData+'"'
        if($path.strokeColor){$svg+=' stroke="'+$path.strokeColor+'" stroke-linejoin="round" stroke-width="'+$path.strokeWidth+'"'}
        $svg+='/>'
    }
    [IO.File]::WriteAllText("$site/assets/$($icon.BaseName).svg",($svg+'</svg>'))
}
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$src=[Drawing.Bitmap]::FromFile((Resolve-Path "$res/drawable-nodpi/launcher.png").Path)
$png=New-Object IO.MemoryStream
$small=New-Object Drawing.Bitmap($src,256,256)
$small.Save($png,[Drawing.Imaging.ImageFormat]::Png)
$icon=New-Object IO.BinaryWriter([IO.File]::Create("$OutDir/app.ico"))
$icon.Write([byte[]](0,0,1,0,1,0,0,0,0,0,1,0,32,0))
$icon.Write([int]$png.Length)
$icon.Write([int]22)
$icon.Write($png.ToArray())
$icon.Dispose()
$small.Dispose()
$src.Dispose()
$lib="$Sdk/lib/net462"
$platforms = [ordered]@{x86='x86';x64='x64';arm64='arm64';universal='anycpu'}
$native = @('x86','x64','arm64')
foreach ($arch in $platforms.Keys) {
    if ($Architecture -ne 'all' -and $arch -ne $Architecture) {continue}
    $platform=$platforms[$arch]
    $zip="$pack-$arch.zip"
    [IO.Compression.ZipFile]::CreateFromDirectory($pack,$zip)
    $archive=[IO.Compression.ZipFile]::Open($zip,[IO.Compression.ZipArchiveMode]::Update)
    try {
        foreach ($cpu in $native) {
            if ($arch -ne 'universal' -and $arch -ne $cpu) {continue}
            $dll="$Sdk/runtimes/win-$cpu/native/WebView2Loader.dll"
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,$dll,"native/$cpu/WebView2Loader.dll") | Out-Null
        }
    } finally { $archive.Dispose() }
    $output="$OutDir/DarsYar-Windows-$arch.exe"
    & $Compiler /nologo /target:winexe "/platform:$platform" /optimize+ /codepage:65001 "/win32icon:$OutDir/app.ico" "/out:$output" "/resource:$zip,desktop.zip" /r:System.Windows.Forms.dll /r:System.Drawing.dll /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll /r:System.Web.Extensions.dll "/r:$lib/Microsoft.Web.WebView2.Core.dll" "/r:$lib/Microsoft.Web.WebView2.WinForms.dll" Program.cs
    if ($LASTEXITCODE -ne 0) {throw "Build failed for $arch"}
    Get-Item $output | Select-Object Name,Length
}
