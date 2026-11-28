package moviles.proyecto.notaviva_backend.dto

import java.time.Instant

/** Contrato uniforme de errores; no devuelve contraseñas, SQL ni trazas. */
data class ApiErrorDto(
    /** Código HTTP de la respuesta. */
    val status: Int,
    /** Código estable que puede interpretar Android. */
    val code: String,
    /** Mensaje legible; conserva el campo error de la API anterior. */
    val error: String,
    /** Ruta solicitada, sin query params. */
    val path: String,
    /** Mensajes por campo, sin los valores rechazados. */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Momento del fallo en UTC. */
    val timestamp: String = Instant.now().toString()
) {
    /** Alias compatible: Android nuevo consume message; clientes anteriores conservan error. */
    val message: String get() = error
}
