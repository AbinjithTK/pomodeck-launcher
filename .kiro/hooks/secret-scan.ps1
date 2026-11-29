# Secret scan for the PomoDeck Launcher repo. Prints only file names and rule names, never the secret.
# Exit 1 when something looks wrong. Scans tracked files plus untracked files that are not ignored.
$ErrorActionPreference = 'Stop'
Set-Location (git rev-parse --show-toplevel)

$files = @(git ls-files) + @(git ls-files --others --exclude-standard) | Sort-Object -Unique
$bad = @()

# Files that must never be committed.
foreach ($f in $files) {
  $leaf = Split-Path $f -Leaf
  if ($leaf -in 'local.properties', 'config.js', 'google-services.json', 'GoogleService-Info.plist') { $bad += "$f : forbidden file" }
  if ($leaf -match '\.(jks|keystore)$') { $bad += "$f : signing key" }
}

# Content rules.
$rules = @{
  'Google API key'      = 'AIza[0-9A-Za-z_\-]{35}'
  'Firebase app id'     = '\d{6,}:(android|web|ios):[0-9a-f]{12,}'
  'Private key block'   = '-----BEGIN [A-Z ]*PRIVATE KEY-----'
  'OAuth client secret' = 'GOCSPX-[0-9A-Za-z_\-]{20,}'
  'Bearer token'        = 'Bearer\s+[A-Za-z0-9\-_\.]{30,}'
}
foreach ($f in $files) {
  if ($f -like '.kiro/hooks/secret-scan.ps1') { continue }
  if ($f -match '\.(png|jpg|jpeg|webp|riv|ttf|otf|jar|apk|aab|zip|so|mp4)$') { continue }
  if (-not (Test-Path -LiteralPath $f -PathType Leaf)) { continue }
  foreach ($r in $rules.GetEnumerator()) {
    if (Select-String -LiteralPath $f -Pattern $r.Value -Quiet) { $bad += "$f : $($r.Key)" }
  }
}

if ($bad.Count) {
  Write-Output "SECRET SCAN FAILED. Do not commit or push until these are fixed:"
  $bad | Sort-Object -Unique | ForEach-Object { Write-Output "  $_" }
  exit 1
}
Write-Output "Secret scan passed: $($files.Count) files checked."
exit 0
