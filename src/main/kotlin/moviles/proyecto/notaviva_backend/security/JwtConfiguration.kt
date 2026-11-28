package moviles.proyecto.notaviva_backend.security

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.core.*
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.*
import java.util.Base64
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** Parámetros externos; ningún secreto de ejecución tiene valor por defecto. */
@ConfigurationProperties(prefix = "notaviva.jwt")
data class JwtProperties(
    /** Clave Base64 de al menos 32 bytes aleatorios. */
    var secretBase64: String = "",
    /** Emisor de nuestros tokens; no es una URL de descubrimiento. */
    var issuer: String = "https://notaviva.local",
    /** Audiencia aceptada por la API. */
    var audience: String = "notaviva-android",
    /** Duración del token en segundos. */
    var ttlSeconds: Long = 1800
)

/** Configura firma HS256 y verificación mediante soporte oficial de Spring Security. */
@Configuration
@EnableConfigurationProperties(JwtProperties::class)
class JwtConfiguration {
    /** @return Clave HMAC; falla al iniciar si falta o es demasiado corta. */
    @Bean
    fun jwtSecret(properties: JwtProperties): SecretKey {
        require(properties.ttlSeconds in 60L..86400L) { "JWT_TTL_SECONDS debe estar entre 60 y 86400" }
        require(properties.issuer.isNotBlank() && properties.audience.isNotBlank()) { "Defina emisor y audiencia JWT" }
        val bytes = try { Base64.getDecoder().decode(properties.secretBase64) }
            catch (_: IllegalArgumentException) { throw IllegalStateException("JWT_SECRET_BASE64 debe ser Base64 válido") }
        require(bytes.size >= 32) { "Defina JWT_SECRET_BASE64 con al menos 32 bytes aleatorios" }
        return SecretKeySpec(bytes, "HmacSHA256")
    }

    /** @return Encoder HS256; no implementamos criptografía propia. */
    @Bean
    fun jwtEncoder(jwtSecret: SecretKey): JwtEncoder =
        NimbusJwtEncoder.withSecretKey(jwtSecret).algorithm(MacAlgorithm.HS256).build()

    /** @return Decoder que verifica firma, timestamps, emisor, audiencia y claims obligatorios. */
    @Bean
    fun jwtDecoder(jwtSecret: SecretKey, properties: JwtProperties): JwtDecoder {
        val decoder = NimbusJwtDecoder.withSecretKey(jwtSecret).macAlgorithm(MacAlgorithm.HS256).build()
        val required = OAuth2TokenValidator<Jwt> { jwt ->
            if (jwt.subject?.toLongOrNull()?.let { it > 0 } == true && jwt.expiresAt != null &&
                jwt.issuedAt != null && jwt.audience?.contains(properties.audience) == true) {
                OAuth2TokenValidatorResult.success()
            } else OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "Claims obligatorios inválidos", null))
        }
        decoder.setJwtValidator(DelegatingOAuth2TokenValidator(JwtValidators.createDefaultWithIssuer(properties.issuer), required))
        return decoder
    }
}
