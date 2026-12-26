# Stores the signing key in this repository's GitHub Actions secrets, so GitHub can build signed APKs.
# Run it once yourself. It prints names only, never the values.
param([string]$Folder = "$HOME\MusicAppSigningKey", [string]$Repo = "VidwathN-Karanth/Music")
$ErrorActionPreference = "Stop"
$OutputEncoding = [Text.Encoding]::ASCII

$secrets = @{ SIGNING_STORE_BASE64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes("$Folder\release.jks")) }
foreach ($line in Get-Content "$Folder\keystore.properties") {
    $name, $value = $line -split "=", 2
    if ($name -and $name -ne "SIGNING_STORE_FILE") { $secrets[$name] = $value }
}
foreach ($name in $secrets.Keys) {
    $secrets[$name] | gh secret set $name --repo $Repo
    if ($LASTEXITCODE -ne 0) { throw "GitHub refused $name. Run 'gh auth status' to check you are signed in." }
    Write-Host "Stored $name"
}
