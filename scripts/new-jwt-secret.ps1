# Genera una clave en memoria, sin imprimirla ni cambiar políticas de Windows.
$ErrorActionPreference = 'Stop'
$jwtBytes = New-Object byte[] 32
$generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $generator.GetBytes($jwtBytes) } finally { $generator.Dispose() }
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtBytes)
Set-Clipboard -Value $env:JWT_SECRET_BASE64
Write-Host 'Clave copiada. Péguela en JWT_SECRET_BASE64 de Render y consérvela privada.'
Write-Host 'No vuelva a generarla para cada despliegue: invalidaría los tokens anteriores.'
