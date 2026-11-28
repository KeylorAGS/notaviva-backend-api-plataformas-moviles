package moviles.proyecto.notaviva_backend.controller

import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.repository.RoleRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import kotlin.test.*

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProfileHttpTest {
    @LocalServerPort var port: Int = 0
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var mapper: ObjectMapper
    private val client = HttpClient.newHttpClient()
    private val created = mutableListOf<String>()
    private val password = "Perfil123456"
    @BeforeEach fun setup() {
        if (roles.findByName("STUDENT").isEmpty) roles.saveAndFlush(Role(name = "STUDENT"))
    }
    @AfterEach fun cleanup() { created.forEach { email -> users.findByEmail(email).ifPresent { users.deleteById(it.id) } } }
    private fun request(method: String, path: String, body: String? = null, token: String? = null): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://localhost:$port$path"))
        token?.let { request.header("Authorization", "Bearer $it") }
        body?.let { request.header("Content-Type", "application/json") }
        request.method(method, if (body == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(body))
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }
    private fun account(): Pair<String, String> {
        val email = "perfil-${UUID.randomUUID()}@example.com"; created += email
        assertEquals(201, request("POST", "/auth/register",
            """{"firstName":"Ana","lastName":"Mora","email":"$email","password":"$password"}""").statusCode())
        val login = request("POST", "/auth/login", """{"email":"$email","password":"$password"}""")
        assertEquals(200, login.statusCode())
        return email to mapper.readTree(login.body()).path("accessToken").asString()
    }
    @Test fun `consulta y actualizacion propia persisten sin exponer password`() {
        val (email, token) = account()
        val result = request("PUT", "/users/me", """{"firstName":"  Ana María  ","lastName":"  Vargas  "}""", token)
        assertEquals(200, result.statusCode())
        val json = mapper.readTree(result.body())
        assertEquals("Ana María", json.path("firstName").asString())
        assertEquals("Vargas", json.path("lastName").asString())
        assertEquals(email, json.path("email").asString())
        assertFalse(json.has("password")); assertFalse(result.body().contains(password))
        assertEquals("Ana María", users.findByEmail(email).orElseThrow().firstName)
        val read = request("GET", "/users/me", token = token)
        assertEquals(200, read.statusCode())
        assertEquals("Vargas", mapper.readTree(read.body()).path("lastName").asString())
    }
    @Test fun `no acepta campos vacios largos ni controles`() {
        val (_, token) = account()
        listOf("""{"firstName":" ","lastName":"Mora"}""",
            """{"firstName":"${"A".repeat(101)}","lastName":"Mora"}""",
            """{"firstName":"Ana\nOtra","lastName":"Mora"}""").forEach { body ->
            val result = request("PUT", "/users/me", body, token)
            assertEquals(400, result.statusCode())
            assertTrue(mapper.readTree(result.body()).has("message"))
        }
    }
    @Test fun `sin sesion no consulta ni actualiza`() {
        assertEquals(401, request("GET", "/users/me").statusCode())
        assertEquals(401, request("PUT", "/users/me", """{"firstName":"Ana","lastName":"Mora"}""").statusCode())
    }
    @Test fun `no cambia roles correo password ni otro usuario`() {
        val (emailA, tokenA) = account()
        val (emailB, _) = account()
        val beforeA = users.findByEmail(emailA).orElseThrow()
        val oldPassword = beforeA.password
        val idB = users.findByEmail(emailB).orElseThrow().id
        val result = request("PUT", "/users/me",
            """{"firstName":"Nuevo","lastName":"Propio","id":$idB,"email":"otro@example.com","roles":["ADMIN"],"password":"Cambiada123","enabled":false}""", tokenA)
        // Según configuración Jackson, campos desconocidos se rechazan o se ignoran. Nunca se aplican.
        assertTrue(result.statusCode() in listOf(200, 400))
        val a = users.findByEmail(emailA).orElseThrow()
        assertEquals(oldPassword, a.password); assertTrue(a.enabled)
        assertEquals(emailA, a.email)
        assertEquals("Ana", users.findByEmail(emailB).orElseThrow().firstName)
        assertEquals(403, request("GET", "/admin/users", token = tokenA).statusCode())
    }
}
