package moviles.proyecto.notaviva_backend.account

import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.studyai.StudyFailure
import moviles.proyecto.notaviva_backend.studyai.StudyFailureKind
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

/**
 * Recuperación de contraseña y verificación de correo con códigos de 6 dígitos.
 * Seguridad: en BD solo se guarda SHA-256(idDelDesafío:código); cada código vence en 15 min, admite 5 intentos
 * y se busca por usuario (no solo por el código), así dos usuarios pueden recibir el mismo número sin conflicto.
 */
@Service
class AccountSecurityService(private val db: JdbcTemplate, private val tx: TransactionTemplate,
    private val encoder: PasswordEncoder, private val mail: AccountMailSender) {
    private val random = SecureRandom()

    /** Resultado de validar un código (se decide dentro de la transacción y se lanza fuera para no perder el intento). */
    private enum class Check { OK, WRONG, INVALID }

    /** Pide un código de recuperación; responde igual exista o no la cuenta. @param rawEmail correo escrito. */
    fun requestReset(rawEmail: String) = request(normalize(rawEmail), "RESET")

    /** Pide un código para verificar el correo del usuario autenticado. */
    fun requestVerification(actor: Long) {
        val email = db.queryForObject("SELECT email FROM users WHERE id=? AND enabled=true", String::class.java, actor)
            ?: bad("Cuenta no disponible")
        request(email, "VERIFY")
    }

    /** Crea el desafío, invalida los anteriores del mismo tipo y envía el código. */
    private fun request(email: String, purpose: String) {
        if (!mail.configured()) throw StudyFailure(StudyFailureKind.UNAVAILABLE, "El envío de correo todavía no está configurado")
        val allowed = tx.execute {
            val global = limit("global", 100)
            val personal = limit("mail-" + hash(email), 3)
            db.update("DELETE FROM account_challenge WHERE expires_at<now()-interval '1 day'")
            global && personal
        } == true
        // Mismo resultado público para cuenta inexistente, cuota agotada y solicitud aceptada.
        if (!allowed) return
        val userId = db.query("SELECT id FROM users WHERE email=? AND enabled=true", { rs, _ -> rs.getLong(1) }, email)
            .firstOrNull() ?: return
        val code = "%06d".format(random.nextInt(1_000_000))
        val challenge = UUID.randomUUID().toString()
        tx.executeWithoutResult {
            db.update("UPDATE account_challenge SET consumed=true WHERE user_id=? AND purpose=? AND consumed=false", userId, purpose)
            db.update("INSERT INTO account_challenge(id,user_id,token_hash,purpose,expires_at) VALUES(?,?,?,?,now()+interval '15 minutes')",
                challenge, userId, hash("$challenge:$code"), purpose)
        }
        if (mail.send(challenge, email, code, purpose)) db.update("UPDATE account_challenge SET dispatched=true WHERE id=?", challenge)
    }

    /** Ventana de 1 hora por bucket. @return true si aún hay cupo. */
    private fun limit(bucket: String, max: Int): Boolean {
        db.update("INSERT INTO account_mail_limit VALUES(?,now(),0) ON CONFLICT DO NOTHING", bucket)
        return db.update("""UPDATE account_mail_limit SET amount=CASE WHEN window_start<now()-interval '1 hour' THEN 1 ELSE amount+1 END,
            window_start=CASE WHEN window_start<now()-interval '1 hour' THEN now() ELSE window_start END
            WHERE bucket=? AND (window_start<now()-interval '1 hour' OR amount<?)""", bucket, max) == 1
    }

    /** Cambia la contraseña con el código y cierra todas las sesiones previas (credentials_version+1). */
    fun reset(rawEmail: String, code: String, password: String) {
        if (password.length < 8 || password.toByteArray(Charsets.UTF_8).size > 72) bad("La contraseña debe tener entre 8 y 72 caracteres")
        val email = normalize(rawEmail)
        val userId = db.query("SELECT id FROM users WHERE email=?", { rs, _ -> rs.getLong(1) }, email).firstOrNull()
            ?: bad(INVALID_CODE)
        val encoded = checkNotNull(encoder.encode(password))
        consume(userId, code, "RESET") {
            db.update("UPDATE users SET password=?,credentials_version=credentials_version+1 WHERE id=?", encoded, userId)
        }
    }

    /** Marca el correo como verificado. */
    fun verify(actor: Long, code: String) = consume(actor, code, "VERIFY") {
        db.update("UPDATE users SET email_verified=true WHERE id=?", actor)
    }

    /** @return {"verified": true|false}. */
    fun status(actor: Long) =
        mapOf("verified" to (db.queryForObject("SELECT email_verified FROM users WHERE id=?", Boolean::class.java, actor) == true))

    /**
     * Valida el código del desafío vigente del usuario. Un fallo suma un intento y se CONFIRMA antes de lanzar
     * el error (si se lanzara dentro de la transacción, el contador se revertiría y el límite no serviría).
     */
    private fun consume(userId: Long, rawCode: String, purpose: String, change: () -> Unit) {
        val code = rawCode.trim()
        if (!code.matches(Regex("\\d{6}"))) bad("El código tiene 6 dígitos")
        val result = tx.execute {
            val enabled = db.queryForObject("SELECT enabled FROM users WHERE id=? FOR UPDATE", Boolean::class.java, userId)
            if (enabled != true) return@execute Check.INVALID
            val row = db.query("""SELECT id, token_hash, attempts FROM account_challenge
                WHERE user_id=? AND purpose=? AND consumed=false AND dispatched=true AND expires_at>now()
                ORDER BY created_at DESC LIMIT 1 FOR UPDATE""",
                { rs, _ -> Triple(rs.getString(1), rs.getString(2), rs.getInt(3)) }, userId, purpose).firstOrNull()
                ?: return@execute Check.INVALID
            val (id, expected, attempts) = row
            if (attempts >= MAX_ATTEMPTS) {
                db.update("UPDATE account_challenge SET consumed=true WHERE id=?", id); return@execute Check.INVALID
            }
            if (!MessageDigest.isEqual(hash("$id:$code").toByteArray(), expected.toByteArray())) {
                db.update("UPDATE account_challenge SET attempts=attempts+1, consumed=(attempts+1>=?) WHERE id=?", MAX_ATTEMPTS, id)
                return@execute Check.WRONG
            }
            db.update("UPDATE account_challenge SET consumed=true WHERE id=?", id)
            change()
            Check.OK
        }
        when (result) {
            Check.OK -> Unit
            Check.WRONG -> bad("Código incorrecto. Revisá el correo e intentá de nuevo.")
            else -> bad(INVALID_CODE)
        }
    }

    private fun normalize(raw: String): String {
        val email = raw.trim().lowercase(Locale.ROOT)
        if (email.length !in 3..254 || !email.contains('@')) bad("Correo inválido")
        return email
    }

    private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun bad(message: String): Nothing = throw InputException(message)

    private companion object {
        /** Intentos fallidos permitidos por código. */
        const val MAX_ATTEMPTS = 5
        const val INVALID_CODE = "Código inválido o vencido. Pedí uno nuevo."
    }
}
