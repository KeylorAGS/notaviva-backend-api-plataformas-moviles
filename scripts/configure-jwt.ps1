# Pegar en la misma terminal de bootRun si Windows bloquea archivos .ps1.
# Conserva la clave de la sesión para que reiniciar no invalide tokens innecesariamente.
if (-not $env:JWT_SECRET_BASE64) {
    $jwtBytes = New-Object byte[] 32
    $jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $jwtRandom.GetBytes($jwtBytes) } finally { $jwtRandom.Dispose() }
    $env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtBytes)
}
$env:JWT_ISSUER = 'https://notaviva.local'
$env:JWT_AUDIENCE = 'notaviva-android'
$env:JWT_TTL_SECONDS = '1800'
Write-Host 'JWT configurado en esta terminal. No se muestra ni se guarda la clave.'
