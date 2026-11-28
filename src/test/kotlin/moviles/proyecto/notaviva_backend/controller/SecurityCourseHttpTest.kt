package moviles.proyecto.notaviva_backend.controller

import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.repository.*
import moviles.proyecto.notaviva_backend.security.JwtTokenService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jwt.*
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import moviles.proyecto.notaviva_backend.security.JwtProperties
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.*
import java.time.Instant
import kotlin.test.*

/** Prueba HTTP real de JWT, roles y propiedad, exclusivamente en una BD terminada en _test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityCourseHttpTest {
    @LocalServerPort var port: Int = 0
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var mapper: JsonMapper
    @Autowired lateinit var encoder: JwtEncoder
    @Autowired lateinit var properties: JwtProperties
    private val client = HttpClient.newHttpClient()

    /** Aísla cada escenario; nunca ejecuta el borrado en una BD de desarrollo. */
    @BeforeEach
    fun prepare() {
        val database = jdbc.queryForObject("select current_database()", String::class.java)
        check(database?.endsWith("_test") == true) { "Estas pruebas requieren una BD exclusiva terminada en _test" }
        jdbc.execute("TRUNCATE TABLE users, roles, privileges, courses RESTART IDENTITY CASCADE")
        roles.saveAndFlush(Role(name = "STUDENT"))
        roles.saveAndFlush(Role(name = "ADMIN"))
    }

    /** Tokens ausentes, malformados y vencidos producen 401 JSON con WWW-Authenticate. */
    @Test
    fun `protege rutas con token obligatorio y comprueba expiracion`() {
        assertError(send("GET", "/courses"), 401, "AUTH_REQUIRED")
        assertError(send("GET", "/courses", token = "invalid.token"), 401, "AUTH_REQUIRED")
        val id = register("expired@una.ac.cr")
        val now = Instant.now()
        val claims = JwtClaimsSet.builder().subject(id.toString()).issuer(properties.issuer)
            .audience(listOf(properties.audience)).issuedAt(now.minusSeconds(600)).expiresAt(now.minusSeconds(300)).build()
        val expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).tokenValue
        val response = send("GET", "/courses", token = expired)
        assertError(response, 401, "AUTH_REQUIRED")
        assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(""))
    }

    /** El actor se toma del JWT; otro usuario no lee ni modifica el curso. */
    @Test
    fun `cursos y temas respetan propiedad aunque se intente otro userId`() {
        register("owner@una.ac.cr"); register("other@una.ac.cr")
        val owner = login("owner@una.ac.cr"); val other = login("other@una.ac.cr")
        val created = send("POST", "/courses", """{"name":"Móviles"}""", owner)
        assertEquals(201, created.statusCode())
        val courseId = mapper.readTree(created.body()).path("id").asLong()
        assertEquals("/courses/$courseId", created.headers().firstValue("Location").orElse(""))
        assertError(send("GET", "/courses/$courseId", token = other), 403, "FORBIDDEN")
        assertError(send("PUT", "/courses/$courseId", """{"name":"Ajeno"}""", other), 403, "FORBIDDEN")
        assertError(send("GET", "/courses?userId=1", token = other), 400, "INVALID_INPUT")
        assertEquals(0, mapper.readTree(send("GET", "/courses", token = other).body()).size())
        val topic = send("POST", "/courses/$courseId/topics", """{"name":"JWT"}""", owner)
        assertEquals(201, topic.statusCode())
        assertError(send("POST", "/courses/$courseId/topics", """{"name":"jwt"}""", owner), 409, "RESOURCE_CONFLICT")
        assertEquals(1, mapper.readTree(send("GET", "/courses/$courseId/topics", token = owner).body()).size())
        assertEquals(0, mapper.readTree(send("GET", "/courses/$courseId/progress", token = owner).body()).path("coveragePercent").asInt())
        assertError(send("GET", "/courses/999999", token = owner), 404, "NOT_FOUND")
    }

    /** ADMIN controla suspensión; un token emitido antes deja de funcionar al suspender. */
    @Test
    fun `roles y suspension afectan requests posteriores sin reinicio`() {
        val studentId = register("student@una.ac.cr")
        val adminId = register("admin-test@una.ac.cr")
        jdbc.update("INSERT INTO user_role(user_id, role_id) SELECT ?, id FROM roles WHERE name = 'ADMIN'", adminId)
        val student = login("student@una.ac.cr"); val admin = login("admin-test@una.ac.cr")
        assertError(send("GET", "/admin/users", token = student), 403, "FORBIDDEN")
        assertEquals(200, send("GET", "/admin/users?page=0&size=20", token = admin).statusCode())
        assertError(send("PATCH", "/admin/users/$studentId/enabled", "{}", admin), 400, "VALIDATION_ERROR")
        assertEquals(200, send("PATCH", "/admin/users/$studentId/enabled", """{"enabled":false}""", admin).statusCode())
        assertError(send("GET", "/users/me", token = student), 401, "AUTH_REQUIRED")
        assertError(send("POST", "/auth/login", """{"email":"student@una.ac.cr","password":"Password123"}"""), 401, "AUTH_FAILED")
        assertEquals(200, send("PATCH", "/admin/users/$studentId/enabled", """{"enabled":true}""", admin).statusCode())
        assertEquals(200, send("GET", "/users/me", token = login("student@una.ac.cr")).statusCode())
    }

    /** @return ID del perfil creado; verifica que registro nunca exponga password. */
    private fun register(email: String): Long {
        val response = send("POST", "/auth/register", """{"firstName":"Ana","lastName":"Prueba","email":"$email","password":"Password123"}""")
        assertEquals(201, response.statusCode())
        val body = mapper.readTree(response.body())
        assertFalse(body.has("password"))
        return body.path("id").asLong()
    }

    /** @return Token del contrato nuevo; no agrega headers Bearer a login público. */
    private fun login(email: String): String {
        val response = send("POST", "/auth/login", """{"email":"$email","password":"Password123"}""")
        assertEquals(200, response.statusCode())
        val body = mapper.readTree(response.body())
        assertEquals("Bearer", body.path("tokenType").asText())
        assertFalse(body.path("user").has("password"))
        return body.path("accessToken").asText().also { assertTrue(it.isNotBlank()) }
    }

    /** Envía un request al servidor real de prueba. */
    private fun send(method: String, path: String, body: String? = null, token: String? = null): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(URI("http://localhost:$port$path"))
        if (token != null) builder.header("Authorization", "Bearer $token")
        if (body != null) builder.header("Content-Type", "application/json")
        builder.method(method, body?.let { HttpRequest.BodyPublishers.ofString(it) } ?: HttpRequest.BodyPublishers.noBody())
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
    }

    /** Comprueba errores coherentes sin stacktrace ni contraseña. */
    private fun assertError(response: HttpResponse<String>, status: Int, code: String) {
        assertEquals(status, response.statusCode())
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"))
        val body = mapper.readTree(response.body())
        assertEquals(status, body.path("status").asInt())
        assertEquals(code, body.path("code").asText())
        assertFalse(body.has("trace")); assertFalse(body.has("password"))
    }
}
