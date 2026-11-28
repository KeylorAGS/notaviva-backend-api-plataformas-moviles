param([string]$BaseUrl = 'http://localhost:8080')
# Solo verifica disponibilidad pública. No registra cuentas ni llama a Gemini.
$ErrorActionPreference = 'Stop'
$base = [Uri]$BaseUrl
if ($base.UserInfo -or $base.Query -or $base.Fragment -or $base.AbsolutePath -ne '/') {
    throw 'Use solo el origen de la API, sin credenciales, rutas ni parámetros.'
}
if ($base.Scheme -ne 'https' -and -not ($base.Scheme -eq 'http' -and $base.Host -in @('localhost', '127.0.0.1', '::1'))) {
    throw 'Cloud debe utilizar HTTPS; HTTP se admite únicamente en localhost.'
}
$origin = $BaseUrl.TrimEnd('/')
foreach ($path in @('/health', '/ready')) {
    $reply = Invoke-RestMethod -Uri "$origin$path" -Method Get -TimeoutSec 60
    if ($reply.status -ne 'UP') { throw "La comprobación $path no devolvió UP" }
    Write-Host "$path OK"
}
Write-Host 'Disponibilidad OK. Todavía debe ejecutar Postman y la llamada real de IA.'
