package moviles.proyecto.notaviva_backend.account

import org.springframework.web.bind.annotation.*
import moviles.proyecto.notaviva_backend.security.CurrentUser

/** Pedido de código de recuperación. */
data class RecoveryRequest(
    /** Correo de la cuenta. */
    val email: String = ""
)

/** Confirmación de recuperación: correo + código de 6 dígitos + contraseña nueva. */
data class RecoveryConfirm(
    /** Correo de la cuenta (el código de 6 dígitos no identifica al usuario por sí solo). */
    val email: String = "",
    /** Código recibido por correo. */
    val token: String = "",
    /** Contraseña nueva. */
    val password: String = ""
)

/** Confirmación de verificación de correo. */
data class VerifyConfirm(
    /** Código recibido por correo. */
    val token: String = ""
)

/** Recuperación de contraseña (pública) y verificación de correo (autenticada). */
@RestController
class AccountSecurityController(private val service: AccountSecurityService, private val actor: CurrentUser) {
    /** @return mensaje neutro: no revela si la cuenta existe. */
    @PostMapping("/auth/recovery/request")
    fun request(@RequestBody body: RecoveryRequest): Map<String, String> {
        service.requestReset(body.email)
        return mapOf("message" to "Si la cuenta existe, te enviamos un código de 6 dígitos. Revisá también correo no deseado.")
    }

    /** @return confirmación; las sesiones anteriores quedan invalidadas. */
    @PostMapping("/auth/recovery/confirm")
    fun reset(@RequestBody body: RecoveryConfirm): Map<String, String> {
        service.reset(body.email, body.token, body.password)
        return mapOf("message" to "Contraseña actualizada. Iniciá sesión nuevamente.")
    }

    /** @return {"verified": bool}. */
    @GetMapping("/users/me/email-verification")
    fun status() = service.status(actor.id())

    /** Envía un código al correo del usuario autenticado. */
    @PostMapping("/users/me/email-verification/request")
    fun verifyRequest(): Map<String, String> {
        service.requestVerification(actor.id())
        return mapOf("message" to "Te enviamos un código de 6 dígitos. Revisá también correo no deseado.")
    }

    /** Valida el código y marca el correo como verificado. */
    @PostMapping("/users/me/email-verification/confirm")
    fun verify(@RequestBody body: VerifyConfirm): Map<String, String> {
        service.verify(actor.id(), body.token)
        return mapOf("message" to "Correo verificado.")
    }
}
