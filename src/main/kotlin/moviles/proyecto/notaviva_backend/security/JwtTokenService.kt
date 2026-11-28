package moviles.proyecto.notaviva_backend.security

import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.*
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

/** Resultado interno de emisión; no representa una entidad ni un DTO HTTP. */
data class IssuedToken(
    /** JWT firmado. */
    val value: String,
    /** Segundos de vigencia nominal. */
    val expiresIn: Long
)

/** Emite tokens después de que AuthService valide las credenciales. */
@Service
class JwtTokenService(private val encoder: JwtEncoder, private val properties: JwtProperties) {
    /** @param userId Identidad validada por el servidor. @return JWT con emisor, audiencia y expiración. */
    fun issue(userId: Long, credentialsVersion: Long = 0): IssuedToken {
        require(userId > 0) { "El usuario debe estar persistido" }
        val now = Instant.now()
        val claims = JwtClaimsSet.builder().issuer(properties.issuer).audience(listOf(properties.audience))
            .subject(userId.toString()).issuedAt(now).notBefore(now).expiresAt(now.plusSeconds(properties.ttlSeconds))
            .id(UUID.randomUUID().toString()).claim("cv", credentialsVersion).build()
        val header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build()
        return IssuedToken(encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue, properties.ttlSeconds)
    }
}
