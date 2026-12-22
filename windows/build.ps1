param([string]$Sdk, [string]$OutDir)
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
        Expand-Archive "$OutDir/webview.zip" $Sdk -Force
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
Copy-Item "$Sdk/lib/net462/Microsoft.Web.WebView2.Core.dll","$Sdk/lib/net462/Microsoft.Web.WebView2.WinForms.dll","$Sdk/runtimes/win-x64/native/WebView2Loader.dll","$Sdk/LICENSE.txt","$Sdk/NOTICE.txt" $pack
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
$zip="$pack.zip"
[IO.Compression.ZipFile]::CreateFromDirectory($pack,$zip)
$lib="$Sdk/lib/net462"
$compiler="$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
& $compiler /nologo /target:winexe /platform:x64 /optimize+ /codepage:65001 "/win32icon:$OutDir/app.ico" "/out:$OutDir/DarsYar-Windows.exe" "/resource:$zip,desktop.zip" /r:System.Windows.Forms.dll /r:System.Drawing.dll /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll /r:System.Web.Extensions.dll "/r:$lib/Microsoft.Web.WebView2.Core.dll" "/r:$lib/Microsoft.Web.WebView2.WinForms.dll" Program.cs
if ($LASTEXITCODE -ne 0) {throw 'Build failed'}
Get-Item "$OutDir/DarsYar-Windows.exe" | Select-Object Name,Length
