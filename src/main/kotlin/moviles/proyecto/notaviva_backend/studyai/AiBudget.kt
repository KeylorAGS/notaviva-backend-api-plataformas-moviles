package moviles.proyecto.notaviva_backend.studyai

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.beans.factory.annotation.Value
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/**
 * Cuota diaria persistente por usuario. Reserva una llamada antes de ir a la IA (sin transacción abierta
 * durante la red) y la DEVUELVE si la IA falla, para que un error del proveedor no gaste la cuota del estudiante.
 */
@Service
class AiBudget(private val db: JdbcTemplate, private val tx: TransactionTemplate,
    /** Llamadas diarias permitidas por usuario. */
    @Value("\${AI_DAILY_LIMIT:30}") private val dailyLimit: Int) {

    /** @param actor usuario autenticado. @param operation llamada a la IA. @return resultado de la operación. */
    fun <T> execute(actor: Long, operation: () -> T): T {
        val key = UUID.randomUUID().toString()
        tx.executeWithoutResult {
            db.update("INSERT INTO study_ai_budget(owner_id) VALUES (?) ON CONFLICT DO NOTHING", actor)
            val count = db.update("""UPDATE study_ai_budget SET
                calls=CASE WHEN quota_day=current_date THEN calls+1 ELSE 1 END,
                quota_day=current_date,lease_key=?,lease_until=now()+interval '3 minutes'
                WHERE owner_id=? AND lease_until<=now()
                AND (quota_day<>current_date OR calls<?)""", key, actor, dailyLimit.coerceIn(1, 1000))
            if (count != 1) throw StudyFailure(StudyFailureKind.UNAVAILABLE,
                "Hay otra solicitud de IA en proceso o alcanzaste el límite diario. Consultá el historial antes de reintentar.")
        }
        var succeeded = false
        try {
            return operation().also { succeeded = true }
        } finally {
            runCatching {
                // Reembolso solo si falló; lease_key garantiza que tocamos nuestra propia reserva.
                db.update("""UPDATE study_ai_budget SET lease_until=now(),lease_key=null,
                    calls=CASE WHEN CAST(? AS boolean) THEN calls ELSE GREATEST(calls-1,0) END
                    WHERE owner_id=? AND lease_key=?""", succeeded, actor, key)
            }
        }
    }
}
