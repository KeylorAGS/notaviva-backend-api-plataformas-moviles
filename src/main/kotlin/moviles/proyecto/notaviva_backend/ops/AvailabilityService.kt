package moviles.proyecto.notaviva_backend.ops

import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service

/** Comprueba disponibilidad local sin llamadas facturables a Gemini. */
@Service
class AvailabilityService(
    private val jdbc: JdbcTemplate,
    @Value("\${GEMINI_API_KEY:}") private val apiKey: String,
    @Value("\${GEMINI_MODEL:}") private val model: String
) {
    /** @return Si la BD responde y existe configuración de IA; no valida la cuota remota. */
    fun ready(): Boolean = try {
        apiKey.isNotBlank() && model.matches(Regex("[A-Za-z0-9._-]+")) &&
            jdbc.queryForObject("select 1", Int::class.java) == 1
    } catch (_: Exception) { false }
}
