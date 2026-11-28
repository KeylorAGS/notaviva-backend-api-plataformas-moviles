# Iniciar desde la raíz del backend: .\scripts\start-local.ps1
$ErrorActionPreference = 'Stop'
foreach ($name in @('DB_PASSWORD')) {
    if (-not [Environment]::GetEnvironmentVariable($name)) { throw "Falta la variable $name" }
}
# Gradle ejecuta la app con el entorno de esta terminal.
& .\gradlew.bat --no-daemon bootRun --args='--spring.profiles.active=dev'
if ($LASTEXITCODE -ne 0) { throw 'Falló el arranque; revise el primer error de Gradle o Spring.' }
