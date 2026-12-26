<#
.SYNOPSIS
    Reproducibly builds FranklinSystemExtras.apk and all 4 Franklin/TvSettings RRO overlays
    from source using Android SDK build-tools + JDK.

.DESCRIPTION
    Outputs compiled APKs into .\build\out\ and copies them into modules\jio_stb_optimize\system\.
    Supply FRANKLIN_KEYSTORE / FRANKLIN_KEY_ALIAS / FRANKLIN_KEY_PASS env vars for release signing,
    or a local ephemeral debug keystore will be generated under .\build\debug.keystore (gitignored).
#>
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$buildDir = Join-Path $repoRoot "build"
$outDir   = Join-Path $buildDir "out"
New-Item -ItemType Directory -Force $buildDir, $outDir | Out-Null

# Locate Android SDK
$sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not (Test-Path $sdkRoot)) { throw "Android SDK not found. Set ANDROID_HOME." }

$btDir = Get-ChildItem (Join-Path $sdkRoot "build-tools") -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
$platJar = Get-ChildItem (Join-Path $sdkRoot "platforms") -Directory | Sort-Object Name -Descending | ForEach-Object { Join-Path $_.FullName "android.jar" } | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $btDir -or -not $platJar) { throw "Missing Android build-tools or android.jar under $sdkRoot" }

$aapt2     = Join-Path $btDir "aapt2.exe"
$d8        = Join-Path $btDir "d8.bat"
$zipalign  = Join-Path $btDir "zipalign.exe"
$apksigner = Join-Path $btDir "apksigner.bat"

# Signing config (auto-creates local debug keystore if none provided)
$ksPath  = if ($env:FRANKLIN_KEYSTORE) { $env:FRANKLIN_KEYSTORE } else { Join-Path $buildDir "debug.keystore" }
$ksAlias = if ($env:FRANKLIN_KEY_ALIAS) { $env:FRANKLIN_KEY_ALIAS } else { "franklin_debug" }
$ksPass  = if ($env:FRANKLIN_KEY_PASS) { $env:FRANKLIN_KEY_PASS } else { "android" }

if (-not (Test-Path $ksPath)) {
    Write-Host "Generating local debug keystore at $ksPath ..."
    & keytool -genkeypair -v -keystore $ksPath -alias $ksAlias -keyalg RSA -keysize 2048 -validity 10000 -storepass $ksPass -keypass $ksPass -dname "CN=FranklinLocal,O=Franklin,C=IN" | Out-Null
}

function Invoke-BuildRRO([string]$name, [string]$srcDir, [string]$destApk) {
    Write-Host "=== Building RRO: $name ==="
    $work = Join-Path $buildDir "rro_$name"
    if (Test-Path $work) { Remove-Item $work -Recurse -Force }
    New-Item -ItemType Directory -Force $work | Out-Null

    $compiled = Join-Path $work "compiled.zip"
    $unaligned = Join-Path $work "unaligned.apk"
    & $aapt2 compile --dir (Join-Path $srcDir "res") -o $compiled
    & $aapt2 link -o $unaligned --manifest (Join-Path $srcDir "AndroidManifest.xml") -I $platJar -R $compiled --auto-add-overlay --min-sdk-version 29 --target-sdk-version 30
    & $zipalign -f -p 4 $unaligned $destApk
    & $apksigner sign --ks $ksPath --ks-key-alias $ksAlias --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" $destApk
}

# 1. Build FranklinSystemExtras.apk
Write-Host "=== Building FranklinSystemExtras.apk ==="
$fxSrc  = Join-Path $repoRoot "src\franklin_extras"
$fxWork = Join-Path $buildDir "franklin_extras"
if (Test-Path $fxWork) { Remove-Item $fxWork -Recurse -Force }
New-Item -ItemType Directory -Force "$fxWork\gen", "$fxWork\classes", "$fxWork\dex" | Out-Null

$fxCompiled = Join-Path $fxWork "res.zip"
$fxResApk   = Join-Path $fxWork "res.apk"
$fxAligned  = Join-Path $fxWork "aligned.apk"
$fxOutApk   = Join-Path $outDir "FranklinSystemExtras.apk"

& $aapt2 compile --dir (Join-Path $fxSrc "res") -o $fxCompiled
& $aapt2 link -o $fxResApk --manifest (Join-Path $fxSrc "AndroidManifest.xml") -I $platJar -R $fxCompiled --java "$fxWork\gen" --auto-add-overlay --min-sdk-version 29 --target-sdk-version 30

$javaFiles = @(Get-ChildItem "$fxSrc\src", "$fxWork\gen" -Recurse -Filter *.java | Select-Object -ExpandProperty FullName)
& javac --release 8 -classpath $platJar -d "$fxWork\classes" $javaFiles

$classFiles = @(Get-ChildItem "$fxWork\classes" -Recurse -Filter *.class | Select-Object -ExpandProperty FullName)
& $d8 --min-api 29 --lib $platJar --output "$fxWork\dex" $classFiles

Copy-Item $fxResApk $fxAligned -Force
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($fxAligned, [System.IO.Compression.ZipArchiveMode]::Update)
try {
    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$fxWork\dex\classes.dex", "classes.dex", [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
} finally {
    $zip.Dispose()
}

& $zipalign -f -p 4 $fxAligned $fxOutApk
& $apksigner sign --ks $ksPath --ks-key-alias $ksAlias --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" $fxOutApk

# 2. Build 4 RRO Overlays
$overlays = @(
    "FrameworksResFranklinOverlay",
    "SettingsProviderFranklinOverlay",
    "SystemUIFranklinOverlay",
    "TvSettingsResolutionOverlay"
)
foreach ($ov in $overlays) {
    Invoke-BuildRRO $ov (Join-Path $repoRoot "src\overlays\$ov") (Join-Path $outDir "$ov.apk")
}

# 3. Copy built artifacts into Magisk module layout
$modSys = Join-Path $repoRoot "modules\jio_stb_optimize\system"
New-Item -ItemType Directory -Force "$modSys\system_ext\priv-app\FranklinSystemExtras", "$modSys\product\overlay", "$modSys\media" | Out-Null
Copy-Item $fxOutApk "$modSys\system_ext\priv-app\FranklinSystemExtras\FranklinSystemExtras.apk" -Force
foreach ($ov in $overlays) {
    Copy-Item (Join-Path $outDir "$ov.apk") "$modSys\product\overlay\$ov.apk" -Force
}
Copy-Item (Join-Path $repoRoot "boot\bootanimation_60fps.zip") "$modSys\media\bootanimation.zip" -Force

Write-Host "Build complete! Artifacts placed in $outDir and staged inside modules\jio_stb_optimize\system\"
