package moviles.proyecto.notaviva_backend.security

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.stereotype.Component

/** Extrae la identidad del contexto ya verificado por Spring Security. */
@Component
class CurrentUser {
    /** @return ID del sub del JWT; nunca se toma de query params o cuerpos JSON. */
    fun id(): Long {
        val principal = SecurityContextHolder.getContext().authentication?.principal
        if (principal !is Jwt) throw AuthenticationCredentialsNotFoundException("Falta una sesión válida")
        return principal.subject?.toLongOrNull()
            ?: throw AuthenticationCredentialsNotFoundException("Identidad inválida")
    }
}
