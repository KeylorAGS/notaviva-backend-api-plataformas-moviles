package moviles.proyecto.notaviva_backend.security

import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.springframework.core.convert.converter.Converter
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Relee estado y roles de la BD en cada request; no confía en roles enviados por el cliente. */
@Component
class DatabaseJwtAuthenticationConverter(private val users: UserRepository) : Converter<Jwt, AbstractAuthenticationToken> {
    /** @return Identidad autenticada si la cuenta existe y sigue habilitada. */
    @Transactional(readOnly = true)
    override fun convert(source: Jwt): AbstractAuthenticationToken {
        val id = source.subject?.toLongOrNull() ?: reject()
        val user = users.findById(id).orElseThrow { invalidAccount() }
        if (!user.enabled || user.tokenExpired) reject()
        val version = (source.claims["cv"] as? Number)?.toLong() ?: 0L
        if (version != user.credentialsVersion) reject()
        val authorities = user.roles.map { SimpleGrantedAuthority("ROLE_" + it.name) }
        return JwtAuthenticationToken(source, authorities, id.toString())
    }

    /** Error OAuth2 que el entry point traduce a 401 JSON. */
    private fun invalidAccount(): OAuth2AuthenticationException =
        OAuth2AuthenticationException(OAuth2Error("invalid_token"), "La sesión no es válida")

    /** Interrumpe autenticación sin revelar datos del usuario. */
    private fun reject(): Nothing = throw invalidAccount()
}
