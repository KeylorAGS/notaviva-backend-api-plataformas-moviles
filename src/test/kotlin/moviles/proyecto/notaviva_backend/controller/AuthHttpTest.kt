package moviles.proyecto.notaviva_backend.controller

import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.repository.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import tools.jackson.databind.ObjectMapper
import kotlin.test.*

/** Verifica HTTP real, validación, errores JSON y exclusión de la contraseña. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthHttpTest {
    @LocalServerPort var port: Int = 0
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var mapper: ObjectMapper
    private val client = HttpClient.newHttpClient()
    private val email = "http-${UUID.randomUUID()}@una.ac.cr"

    /** Prepara el rol para el registro HTTP. */
    @BeforeEach
    fun prepare() {
        if (roles.findByName("STUDENT").isEmpty) roles.saveAndFlush(Role(name = "STUDENT"))
    }

    /** El servidor usa otra transacción; elimina solo el usuario de esta prueba. */
    @AfterEach
    fun cleanup() { users.findByEmail(email).ifPresent { users.deleteById(it.id) } }

    /** Comprueba 201, 409 y 401, sin password en las respuestas. */
    @Test
    fun `registro duplicado y credenciales incorrectas tienen contrato correcto`() {
        val body = """{"firstName":"Ana","lastName":"Mora","email":"$email","password":"Password123"}"""
        val created = post("/auth/register", body)
        assertEquals(201, created.statusCode())
        assertTrue(created.headers().firstValue("Content-Type").orElse("").contains("application/json"))
        assertEquals(email, mapper.readTree(created.body()).path("email").asText())
        assertFalse(mapper.readTree(created.body()).has("password"))
        assertError(post("/auth/register", body), 409, "EMAIL_EXISTS")
        assertError(post("/auth/login", """{"email":"$email","password":"Incorrecta123"}"""), 401, "AUTH_FAILED")
    }

    /** Comprueba errores de campos y JSON roto sin filtrar la entrada. */
    @Test
    fun `datos inválidos devuelven 400 sin exponer contraseña`() {
        val invalid = post("/auth/register", """{"firstName":"","lastName":"Mora","email":"mal","password":"secret"}""")
        assertError(invalid, 400, "VALIDATION_ERROR")
        assertTrue(mapper.readTree(invalid.body()).path("fieldErrors").has("email"))
        assertFalse(invalid.body().contains("secret"))
        assertError(post("/auth/login", "{"), 400, "INVALID_JSON")
        val request = HttpRequest.newBuilder(URI("http://localhost:$port/courses")).GET().build()
        assertError(client.send(request, HttpResponse.BodyHandlers.ofString()), 401, "AUTH_REQUIRED")
    }

    /** Envía JSON al puerto aleatorio de Spring. */
    private fun post(path: String, body: String): HttpResponse<String> = client.send(
        HttpRequest.newBuilder(URI("http://localhost:$port$path")).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())

    /** Valida estado, código estable y estructura del error. */
    private fun assertError(response: HttpResponse<String>, status: Int, code: String) {
        assertEquals(status, response.statusCode())
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"))
        val body = mapper.readTree(response.body())
        assertEquals(status, body.path("status").asInt())
        assertEquals(code, body.path("code").asText())
        assertTrue(body.has("timestamp"))
        assertTrue(body.has("path"))
        assertTrue(body.has("error"))
    }
}
