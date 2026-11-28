package moviles.proyecto.notaviva_backend.account

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Envía los códigos por API HTTPS (Render gratuito bloquea los puertos SMTP).
 * Proveedor principal: Brevo (BREVO_API_KEY), que permite un remitente verificado sin dominio propio.
 * Alternativa: Resend (RESEND_API_KEY), que sin dominio verificado solo entrega al dueño de la cuenta.
 * No registra destinatarios ni códigos.
 */
@Component
class AccountMailSender(
    private val json: JsonMapper,
    /** Clave de la API de Brevo. */
    @Value("\${BREVO_API_KEY:}") private val brevoKey: String,
    /** Clave de la API de Resend (opcional). */
    @Value("\${RESEND_API_KEY:}") private val resendKey: String,
    /** Remitente: "NotaViva <correo@verificado>" o solo el correo. */
    @Value("\${MAIL_FROM:}") private val from: String
) {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER).build()

    /** @return true si hay un proveedor y un remitente configurados. */
    fun configured() = from.isNotBlank() && (brevoKey.isNotBlank() || resendKey.isNotBlank())

    /**
     * @param id ID del desafío (clave de idempotencia en Resend). @param code código de 6 dígitos.
     * @param purpose RESET o VERIFY. @return true si el proveedor aceptó el envío.
     */
    fun send(id: String, email: String, code: String, purpose: String): Boolean {
        if (!configured()) return false
        val action = if (purpose == "RESET") "restablecer tu contraseña" else "verificar tu correo"
        val subject = "NotaViva: tu código es $code"
        val text = "Usá este código en NotaViva para $action:\n\n$code\n\n" +
            "Vence en 15 minutos, admite 5 intentos y solo se puede usar una vez. Si no lo solicitaste, ignorá este correo."
        return try {
            val request = if (brevoKey.isNotBlank()) brevo(email, subject, text) else resend(id, email, subject, text)
            client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() in 200..299
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt(); false
        } catch (e: Exception) {
            false
        }
    }

    /** POST https://api.brevo.com/v3/smtp/email con remitente verificado. */
    private fun brevo(email: String, subject: String, text: String): HttpRequest {
        val (name, address) = sender()
        val payload = mapOf("sender" to mapOf("name" to name, "email" to address),
            "to" to listOf(mapOf("email" to email)), "subject" to subject, "textContent" to text)
        return HttpRequest.newBuilder(URI("https://api.brevo.com/v3/smtp/email")).timeout(Duration.ofSeconds(15))
            .header("api-key", brevoKey).header("Content-Type", "application/json").header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build()
    }

    /** POST https://api.resend.com/emails (se mantiene como alternativa). */
    private fun resend(id: String, email: String, subject: String, text: String): HttpRequest {
        val payload = mapOf("from" to from, "to" to listOf(email), "subject" to subject, "text" to text)
        return HttpRequest.newBuilder(URI("https://api.resend.com/emails")).timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer $resendKey").header("Content-Type", "application/json")
            .header("Idempotency-Key", id).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build()
    }

    /** Separa "Nombre <correo>" en sus partes; sin nombre usa "NotaViva". */
    private fun sender(): Pair<String, String> {
        val match = Regex("^\\s*(.*?)\\s*<([^>]+)>\\s*$").find(from)
        return if (match != null) match.groupValues[1].ifBlank { "NotaViva" } to match.groupValues[2].trim()
        else "NotaViva" to from.trim()
    }
}
