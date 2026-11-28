package moviles.proyecto.notaviva_backend.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/** Lectura del registro de uso de IA (tabla study_ai_budget, sin entidad JPA). */
@Repository
class AiUsageRepository(private val db: JdbcTemplate) {
    /** @return llamadas a la IA reservadas hoy por todos los usuarios. */
    fun callsToday(): Long =
        db.queryForObject("SELECT coalesce(sum(calls),0) FROM study_ai_budget WHERE quota_day = current_date", Long::class.java) ?: 0
}
