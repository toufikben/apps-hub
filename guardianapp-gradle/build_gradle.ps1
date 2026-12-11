$ErrorActionPreference = 'Stop'
$Root = $PSScriptRoot
$GradleHome = "C:\Users\Administrator\AppData\Local\Temp\opencode\gradle-8.13"
$GradleBat = "$GradleHome\bin\gradle.bat"
if (-not (Test-Path $GradleBat)) {
    $zip = "C:\Users\Administrator\AppData\Local\Temp\opencode\gradle-8.13-bin.zip"
    if (-not (Test-Path $zip)) {
        Invoke-WebRequest -Uri "https://services.gradle.org/distributions/gradle-8.13-bin.zip" -OutFile $zip
    }
    Expand-Archive -Path $zip -DestinationPath "C:\Users\Administrator\AppData\Local\Temp\opencode" -Force
}
$pwLines = Get-Content "C:\Users\Administrator\AppData\Local\Temp\opencode\guardian-secrets\passwords.txt"
$env:GUARDIAN_STORE_PASS = ($pwLines | Where-Object { $_ -like 'STORE_PASSWORD=*' }) -replace '^STORE_PASSWORD=',''
$env:GUARDIAN_KEY_PASS = ($pwLines | Where-Object { $_ -like 'KEY_PASSWORD=*' }) -replace '^KEY_PASSWORD=',''
$env:GUARDIAN_KEY_ALIAS = "upload"
$env:GUARDIAN_KEYSTORE = "C:\Users\Administrator\Documents\Default Project\guardianapp\upload.keystore"
Set-Location $Root
& $GradleBat wrapper --gradle-version 8.13 --distribution-type bin
& $GradleBat :app:assembleRelease :app:bundleRelease --no-daemon
$Aab = Get-ChildItem "$Root\app\build\outputs\bundle\release\*.aab" | Select-Object -First 1
$Apk = Get-ChildItem "$Root\app\build\outputs\apk\release\*.apk" | Select-Object -First 1
Write-Host "AAB: $($Aab.FullName) $($Aab.Length)"
Write-Host "APK: $($Apk.FullName) $($Apk.Length)"
if ($Aab) { Copy-Item $Aab.FullName "C:\Users\Administrator\Documents\Default Project\guardianapp\guardian.aab" -Force }
