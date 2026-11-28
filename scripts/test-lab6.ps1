# Ejecutar desde la raíz del backend con JDK 17. No consume Gemini ni despliega.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    if (-not $env:TEST_DB_URL -or $env:TEST_DB_URL -notmatch '/[^/?]*_test(?:\?|$)') {
        throw 'TEST_DB_URL debe identificar una base exclusiva terminada en _test.'
    }
    if (-not $env:TEST_DB_USER -or -not $env:TEST_DB_PASSWORD) {
        throw 'Defina TEST_DB_USER y TEST_DB_PASSWORD en esta terminal.'
    }
    & .\gradlew.bat --version
    if ($LASTEXITCODE -ne 0) { throw 'Revise JAVA_HOME y Gradle.' }
    & .\gradlew.bat --no-daemon clean test bootJar
    if ($LASTEXITCODE -ne 0) { throw 'La verificación falló. Revise build/reports/tests/test/index.html y la consola.' }
    Write-Host 'Suite y bootJar terminados. Este resultado no acredita cloud ni Gemini real.'
} finally { Pop-Location }
