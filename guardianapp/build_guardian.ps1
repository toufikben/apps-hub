$ErrorActionPreference = 'Stop'
$Sdk = $env:ANDROID_HOME
$Bt = Join-Path $Sdk 'build-tools\36.0.0'
$AndroidJar = Join-Path $Sdk 'platforms\android-36\android.jar'
$Javac = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin\javac.exe'
$Keytool = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin\keytool.exe'
$Root = $PSScriptRoot
$Out = Join-Path $Root 'build'
if (Test-Path $Out) { Remove-Item $Out -Recurse -Force }
New-Item -ItemType Directory -Force -Path (Join-Path $Out 'classes'), (Join-Path $Out 'dex'), (Join-Path $Out 'gen'), (Join-Path $Out 'deps') | Out-Null
$ZxingJar = Join-Path $Out 'deps\zxing.jar'
if (-not (Test-Path $ZxingJar)) {
    Invoke-WebRequest -Uri 'https://maven-central.storage-download.googleapis.com/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar' -OutFile $ZxingJar
}

& (Join-Path $Bt 'aapt2.exe') compile --dir (Join-Path $Root 'res') -o (Join-Path $Out 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

& (Join-Path $Bt 'aapt2.exe') link --java (Join-Path $Out 'gen') -o (Join-Path $Out 'base.apk') -I $AndroidJar --manifest (Join-Path $Root 'AndroidManifest.xml') --min-sdk-version 26 --target-sdk-version 36 (Join-Path $Out 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

$Sources = Get-ChildItem (Join-Path $Root 'src') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$RFiles = Get-ChildItem $Out -Recurse -Filter R.java -ErrorAction SilentlyContinue
if ($RFiles) { $Sources += $RFiles | ForEach-Object { $_.FullName } }
& $Javac -encoding UTF-8 -cp "$AndroidJar;$ZxingJar" -d (Join-Path $Out 'classes') $Sources
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

$ClassFiles = Get-ChildItem (Join-Path $Out 'classes') -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& (Join-Path $Bt 'd8.bat') --output (Join-Path $Out 'dex') $ZxingJar $ClassFiles
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

Copy-Item (Join-Path $Out 'base.apk') (Join-Path $Out 'withdex.apk')
python -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a'); z.write(sys.argv[2],'classes.dex'); z.close()" (Join-Path $Out 'withdex.apk') (Join-Path $Out 'dex\classes.dex')
if ($LASTEXITCODE -ne 0) { throw 'dex add failed' }

& (Join-Path $Bt 'zipalign.exe') -f -p 4 (Join-Path $Out 'withdex.apk') (Join-Path $Out 'aligned.apk')
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

$Ks = Join-Path $Root 'debug.keystore'
if (-not (Test-Path $Ks)) {
    & $Keytool -genkeypair -v -keystore $Ks -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname 'CN=Android Debug,O=Android,C=US'
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}
& (Join-Path $Bt 'apksigner.bat') sign --ks $Ks --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out (Join-Path $Root 'guardian-debug.apk') (Join-Path $Out 'aligned.apk')
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }
Write-Host "BUILT: $(Join-Path $Root 'guardian-debug.apk')"
