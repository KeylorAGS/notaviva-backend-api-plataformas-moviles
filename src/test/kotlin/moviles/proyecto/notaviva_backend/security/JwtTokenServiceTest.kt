package moviles.proyecto.notaviva_backend.security

import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.*
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import java.time.Instant
import java.util.Base64
import kotlin.test.*

/** Prueba criptográfica local sin mocks, PostgreSQL ni conexión a proveedores. */
class JwtTokenServiceTest {
    private val properties = JwtProperties(secretBase64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 }))
    private val config = JwtConfiguration()
    private val secret = config.jwtSecret(properties)
    private val encoder = config.jwtEncoder(secret)
    private val decoder = config.jwtDecoder(secret, properties)

    /** Comprueba firma válida, identidad, audiencia y expiración. */
    @Test
    fun `emite un token verificable con identidad y vigencia`() {
        val issued = JwtTokenService(encoder, properties).issue(17)
        val jwt = decoder.decode(issued.value)
        assertEquals("17", jwt.subject)
        assertEquals(properties.issuer, jwt.issuer.toString())
        assertTrue(jwt.audience?.contains(properties.audience) == true)
        assertEquals(1800L, issued.expiresIn)
        assertEquals(1800L, checkNotNull(jwt.expiresAt).epochSecond - checkNotNull(jwt.issuedAt).epochSecond)
    }

    /** Cambiar la clave rompe la firma aunque el cuerpo parezca válido. */
    @Test
    fun `rechaza firma de otra clave`() {
        val issued = JwtTokenService(encoder, properties).issue(17)
        val other = properties.copy(secretBase64 = Base64.getEncoder().encodeToString(ByteArray(32) { 9 }))
        val otherDecoder = config.jwtDecoder(config.jwtSecret(other), other)
        assertFailsWith<JwtException> { otherDecoder.decode(issued.value) }
    }

    /** Rechaza un token vencido más allá de la tolerancia del reloj. */
    @Test
    fun `rechaza expirado aun con firma válida`() {
        val now = Instant.now()
        val claims = JwtClaimsSet.builder().issuer(properties.issuer).subject("17")
            .audience(listOf(properties.audience)).issuedAt(now.minusSeconds(600))
            .expiresAt(now.minusSeconds(300)).build()
        val signed = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
        assertFailsWith<JwtException> { decoder.decode(signed.tokenValue) }
    }

    /** Una audiencia diferente se rechaza aunque firme nuestro propio encoder. */
    @Test
    fun `rechaza audiencia incorrecta`() {
        val signed = JwtTokenService(encoder, properties.copy(audience = "otro-cliente")).issue(17)
        assertFailsWith<JwtException> { decoder.decode(signed.value) }
    }
}
