# Creates the app's release signing key and gives it to GitHub Actions. Run it yourself, in your own
# terminal, so the password is typed only by you. Running it again keeps the existing key.
$folder = if ($env:WORKOUT_SIGNING_DIR) { $env:WORKOUT_SIGNING_DIR } else { Join-Path $env:USERPROFILE 'workout-signing' }
$key = Join-Path $folder 'release.jks'
$passwordFile = Join-Path $folder 'password.txt'
$keytool = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'

function Read-Password([string]$prompt) {
    [Net.NetworkCredential]::new('', (Read-Host $prompt -AsSecureString)).Password
}

if (Test-Path $key) {
    if (-not (Test-Path $passwordFile)) { throw "Found $key but not $passwordFile. Restore it from your backup." }
    $password = (Get-Content $passwordFile -Raw).Trim()
    Write-Host "Keeping the key already in $folder"
} else {
    do {
        $password = Read-Password 'Choose a password for the key (10 characters or more)'
        $ok = $password -cmatch '^[!-~][ -~]{8,}[!-~]$'
        if (-not $ok) {
            Write-Host 'Use at least 10 letters, digits or symbols, with no space at either end.'
        } elseif ((Read-Password 'Type it again') -cne $password) {
            $ok = $false
            Write-Host 'Those did not match.'
        }
    } until ($ok)
}

New-Item -ItemType Directory -Force $folder | Out-Null
# Passed to keytool through the environment so it never appears on a command line.
$env:WORKOUT_KEY_PASSWORD = $password
try {
    if (-not (Test-Path $key)) {
        & $keytool -genkeypair -keystore $key -storetype PKCS12 -alias workout -keyalg RSA -keysize 4096 `
            -validity 10950 -dname 'CN=Workout' '-storepass:env' WORKOUT_KEY_PASSWORD
        if ($LASTEXITCODE -ne 0) { throw 'The key could not be created.' }
        [IO.File]::WriteAllText($passwordFile, $password)
    }
    $details = & $keytool -list -v -keystore $key -alias workout '-storepass:env' WORKOUT_KEY_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw "The password in $passwordFile does not open the key." }
} finally {
    Remove-Item Env:WORKOUT_KEY_PASSWORD
}

$sha1 = ($details | Select-String 'SHA1:\s*([0-9A-F:]+)').Matches[0].Groups[1].Value

# gh reads each value from its input, so neither appears on a command line.
$OutputEncoding = [Text.Encoding]::ASCII
$uploaded = $true
Push-Location $PSScriptRoot
try {
    [Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | gh secret set RELEASE_KEYSTORE_BASE64
    if ($LASTEXITCODE -ne 0) { $uploaded = $false }
    $password | gh secret set RELEASE_KEYSTORE_PASSWORD
    if ($LASTEXITCODE -ne 0) { $uploaded = $false }
} catch {
    $uploaded = $false
} finally {
    Pop-Location
}

Write-Host ''
Write-Host "Key:   $key"
Write-Host "SHA-1: $sha1"
Write-Host ''
if (-not $uploaded) {
    Write-Warning 'GitHub did not get the key. Check "gh auth status", then run this script again.'
}
Write-Host 'Next:'
Write-Host '  1. Add the SHA-1 above in Firebase: Project settings > Your apps > Add fingerprint.'
Write-Host "  2. Back up the whole folder $folder somewhere private."
