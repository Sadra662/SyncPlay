# Build on Windows with a JDK 17+ and Android SDK Platform 35 and Build Tools 35.0.0.
param(
    [Parameter(Mandatory)] [string] $Sdk,
    [Parameter(Mandatory)] [string] $Jdk,
    [Parameter(Mandatory)] [string] $Libraries,
    [Parameter(Mandatory)] [string] $Output,
    [Parameter(Mandatory)] [string] $Keystore,
    [Parameter(Mandatory)] [string] $KeyAlias,
    [switch] $Preview
)
$ErrorActionPreference = 'Stop'
if (!$env:SYNCPLAY_KEYSTORE_PASSWORD) { throw 'Set SYNCPLAY_KEYSTORE_PASSWORD before signing.' }
$env:JAVA_HOME = (Resolve-Path -LiteralPath $Jdk).Path
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$tools = Join-Path $Sdk 'build-tools\35.0.0'
$androidJar = Join-Path $Sdk 'platforms\android-35\android.jar'
$work = New-Item -ItemType Directory -Force -Path $Output
if ($work.FullName -match '[^\u0020-\u007E]') { throw 'On Windows, use an ASCII-only Output path for AAPT2.' }
$stage = New-Item -ItemType Directory -Force -Path (Join-Path $work.FullName 'source')
# AAPT2 for Windows cannot reliably open input paths containing non-ASCII characters.
Copy-Item -LiteralPath "$PSScriptRoot\res","$PSScriptRoot\src","$PSScriptRoot\AndroidManifest.xml" -Destination $stage.FullName -Recurse -Force
if ($Preview) {
    $manifestPath = Join-Path $stage.FullName 'AndroidManifest.xml'
    $manifest = Get-Content -Raw -LiteralPath $manifestPath
    $manifest.Replace('package="app.syncplay.lan"', 'package="app.syncplay.lan.preview"').Replace('android:label="SyncPlay"', 'android:label="SyncPlay Preview"') |
        Set-Content -LiteralPath $manifestPath -Encoding utf8
}
$assets = New-Item -ItemType Directory -Force -Path (Join-Path $stage.FullName 'assets')
Copy-Item -LiteralPath "$PSScriptRoot\..\mobile" -Destination $assets.FullName -Recurse -Force
Copy-Item -LiteralPath "$PSScriptRoot\licenses" -Destination $assets.FullName -Recurse -Force
$librariesByHash = [ordered]@{
    'nanohttpd-2.3.1.jar' = 'DE864C47818157141A24C9ACB36DF0C47D7BF15B7FF48C90610F3EB4E5DF0E58'
    'nanohttpd-websocket-2.3.1.jar' = '8F81A852052B62DEE7BB85C232E367369C3AC25FBC59FB62151E56A31AA3BB8A'
    'zxing-core-3.5.3.jar' = '8D8064C1636FDAEF7189DD9055C7D59950A8940A12F2293956446EC3C109FD82'
}
$jars = foreach ($filename in $librariesByHash.Keys) {
    $jar = (Resolve-Path -LiteralPath (Join-Path $Libraries $filename)).Path
    if ((Get-FileHash -LiteralPath $jar).Hash -ne $librariesByHash[$filename]) { throw "Checksum mismatch for $filename" }
    $jar
}
$appSource = Join-Path $stage.FullName 'src'
$classes = New-Item -ItemType Directory -Force -Path (Join-Path $work.FullName 'classes')
$dex = New-Item -ItemType Directory -Force -Path (Join-Path $work.FullName 'dex')

function Invoke-AndroidBuildTool {
    param([string] $Executable, [string[]] $ToolArgs)
    & $Executable @ToolArgs
    if ($LASTEXITCODE -ne 0) { throw "$Executable failed with exit code $LASTEXITCODE." }
}

$compiled = Join-Path $work.FullName 'resources.zip'
$unsigned = Join-Path $work.FullName 'app-unsigned.apk'
$aligned = Join-Path $work.FullName 'app-aligned.apk'
$apk = Join-Path $work.FullName 'SyncPlay-Android.apk'

Invoke-AndroidBuildTool "$tools\aapt2.exe" @('compile','--dir',"$($stage.FullName)\res",'-o',$compiled)
Invoke-AndroidBuildTool "$tools\aapt2.exe" @('link','-I',$androidJar,'--manifest',"$($stage.FullName)\AndroidManifest.xml",'-A',$assets.FullName,'-o',$unsigned,$compiled)
$sourceFiles = (Get-ChildItem -LiteralPath $appSource -Recurse -Filter '*.java').FullName
Invoke-AndroidBuildTool "$env:JAVA_HOME\bin\javac.exe" (@('-encoding','UTF-8','--release','8','-classpath',((@($androidJar) + $jars) -join ';'),'-d',$classes.FullName) + $sourceFiles)
$classFiles = (Get-ChildItem -LiteralPath $classes.FullName -Recurse -Filter '*.class').FullName
Invoke-AndroidBuildTool "$tools\d8.bat" (@('--min-api','26','--lib',$androidJar,'--output',$dex.FullName) + $classFiles + $jars)
foreach ($file in (Get-ChildItem -LiteralPath $dex.FullName -Filter 'classes*.dex')) {
    Invoke-AndroidBuildTool "$env:JAVA_HOME\bin\jar.exe" @('uf',$unsigned,'-C',$dex.FullName,$file.Name)
}
Invoke-AndroidBuildTool "$tools\zipalign.exe" @('-f','4',$unsigned,$aligned)
Invoke-AndroidBuildTool "$tools\apksigner.bat" @('sign','--ks',$Keystore,'--ks-key-alias',$KeyAlias,'--ks-pass','env:SYNCPLAY_KEYSTORE_PASSWORD','--out',$apk,$aligned)
Invoke-AndroidBuildTool "$tools\apksigner.bat" @('verify','--verbose',$apk)
Invoke-AndroidBuildTool "$tools\zipalign.exe" @('-c','4',$apk)
Invoke-AndroidBuildTool "$tools\aapt2.exe" @('dump','badging',$apk)
Get-FileHash -LiteralPath $apk
