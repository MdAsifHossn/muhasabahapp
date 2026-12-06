# Creates the app's release signing key ONCE and writes keystore.properties (both stay out of git).
# Run from the repo root:  powershell -ExecutionPolicy Bypass -File tools\make-key.ps1
# You type the password yourself; it is never shown or printed.
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$keyDir = "D:\Asif\muhasabah-keys"
$jks = Join-Path $keyDir "muhasabah-release.jks"
$props = Join-Path $root "keystore.properties"
$keytool = "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"

if (Test-Path $jks) { Write-Host "Key already exists: $jks  (never make a second one — updates would break)"; exit 1 }
if (Test-Path $props) { Write-Host "keystore.properties already exists — nothing to do."; exit 1 }

$p1 = Read-Host "নতুন পাসওয়ার্ড দিন (কমপক্ষে ৬ অক্ষর)" -AsSecureString
$p2 = Read-Host "আবার একই পাসওয়ার্ড দিন" -AsSecureString
$plain1 = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($p1))
$plain2 = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($p2))
if ($plain1 -ne $plain2) { Write-Host "দুটি পাসওয়ার্ড মেলেনি।"; exit 1 }
if ($plain1.Length -lt 6) { Write-Host "পাসওয়ার্ড অন্তত ৬ অক্ষরের হতে হবে।"; exit 1 }

New-Item -ItemType Directory -Force $keyDir | Out-Null
$env:MUHASABAH_KEY_PW = $plain1
& $keytool -genkeypair -keystore $jks -storetype PKCS12 -alias muhasabah -keyalg RSA -keysize 2048 -validity 10000 `
    -dname "CN=Muhasabah, O=Muhasabah, C=BD" -storepass:env MUHASABAH_KEY_PW -keypass:env MUHASABAH_KEY_PW
Remove-Item Env:\MUHASABAH_KEY_PW
if (-not (Test-Path $jks)) { Write-Host "Key তৈরি হয়নি।"; exit 1 }

$escaped = $plain1.Replace('\', '\\')
@(
    ("storeFile=" + $jks.Replace('\', '/')),
    "storePassword=$escaped",
    "keyAlias=muhasabah",
    "keyPassword=$escaped"
) | Set-Content -Path $props -Encoding ascii
$plain1 = $null; $plain2 = $null

Write-Host ""
Write-Host "হয়ে গেছে। Key: $jks"
Write-Host "এখনই এই ফাইল আর পাসওয়ার্ডের একটি কপি নিরাপদ জায়গায় (যেমন Google Drive / পেনড্রাইভ) রাখুন।"
Write-Host "এগুলো হারালে অ্যাপের আর কোনো আপডেট দেওয়া যাবে না।"
