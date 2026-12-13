# Copies the 5 GitHub Actions secrets to the clipboard one at a time (values are never printed).
# Run from the repo root:  powershell -ExecutionPolicy Bypass -File tools\copy-secrets.ps1
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$props = @{}
foreach ($line in [IO.File]::ReadAllLines((Join-Path $root "keystore.properties"))) {
    $i = $line.IndexOf("=")
    if ($i -gt 0 -and -not $line.TrimStart().StartsWith("#")) { $props[$line.Substring(0, $i).Trim()] = $line.Substring($i + 1).Trim() }
}
$jks = $props["storeFile"]
if (-not [IO.Path]::IsPathRooted($jks)) { $jks = Join-Path $root $jks }

$items = [ordered]@{
    "KEYSTORE_BASE64"      = [Convert]::ToBase64String([IO.File]::ReadAllBytes($jks))
    "KEYSTORE_PASSWORD"    = $props["storePassword"]
    "KEY_ALIAS"            = $props["keyAlias"]
    "KEY_PASSWORD"         = $props["keyPassword"]
    "GOOGLE_SERVICES_JSON" = [IO.File]::ReadAllText((Join-Path $root "app\google-services.json"))
}

Start-Process "https://github.com/MdAsifHossn/muhasabahapp/settings/secrets/actions/new"
Write-Host ""
Write-Host "GitHub-er 'New secret' pata browser-e khulse." -ForegroundColor Cyan
$n = 0
foreach ($name in $items.Keys) {
    $n++
    Set-Clipboard -Value $items[$name]
    Write-Host ""
    Write-Host "[$n/5]  Name ghore likhun:  $name" -ForegroundColor Yellow
    Write-Host "       Secret ghore Ctrl+V korun, tarpor 'Add secret' chapun."
    if ($n -lt 5) {
        Write-Host "       Tarpor abar 'New repository secret' chapun."
        [void](Read-Host "       Hoye gele ekhane Enter chapun")
    } else {
        [void](Read-Host "       Hoye gele ekhane Enter chapun")
    }
}
Set-Clipboard -Value " "
Write-Host ""
Write-Host "Shob 5ta secret dewa sesh. Clipboard khali kora holo." -ForegroundColor Green
