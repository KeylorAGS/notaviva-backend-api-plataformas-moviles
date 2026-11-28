# Ejecutar en la misma terminal desde la que se iniciará Gradle.
$env:DB_URL = 'jdbc:postgresql://localhost:5432/notaviva_lab6'
$env:DB_USER = 'notaviva'
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5432/notaviva_lab6_test'
$env:TEST_DB_USER = 'notaviva'
$dbSecret = Read-Host 'Contraseña del rol PostgreSQL notaviva' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $dbSecret).Password
$env:TEST_DB_PASSWORD = $env:DB_PASSWORD
$env:SEED_ADMIN_ENABLED = 'true'
$env:SEED_ADMIN_EMAIL = 'admin@notaviva.app'
$adminSecret = Read-Host 'Contraseña NUEVA para el admin (mínimo 8 caracteres, máximo 72 bytes)' -AsSecureString
$env:SEED_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $adminSecret).Password
$env:SEED_DEMO_ENABLED = 'true'
$env:SEED_DEMO_EMAIL = 'maria@una.ac.cr'
$demoSecret = Read-Host 'Contraseña NUEVA para Maria (mínimo 8 caracteres, máximo 72 bytes)' -AsSecureString
$env:SEED_DEMO_PASSWORD = [System.Net.NetworkCredential]::new('', $demoSecret).Password
Write-Host 'Variables definidas en esta terminal. No se ha creado ningún archivo con claves.'
