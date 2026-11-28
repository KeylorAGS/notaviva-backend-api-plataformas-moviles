package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.exception.*
import moviles.proyecto.notaviva_backend.repository.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import kotlin.test.*

/** Integra servicio, BCrypt y PostgreSQL con rollback tras cada prueba. */
@SpringBootTest
@Transactional
class AuthServiceTest {
    @Autowired lateinit var service: AuthService
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var encoder: PasswordEncoder

    /** Prepara el único rol que permite asignar el registro. */
    @BeforeEach
    fun prepareRole() { roles.saveAndFlush(Role(name = "STUDENT")) }

    /** Comprueba normalización, hash, rol y validación de credenciales. */
    @Test
    fun `registro cifra clave y login compara con BCrypt`() {
        val user = service.register(" Ana ", " Mora ", " ANA@UNA.AC.CR ", "Password123")
        assertEquals("ana@una.ac.cr", user.email)
        assertEquals("Ana", user.firstName)
        assertNotEquals("Password123", user.password)
        assertTrue(encoder.matches("Password123", user.password))
        assertEquals(setOf("STUDENT"), user.roles.map { it.name }.toSet())
        assertEquals(user.id, service.login("ANA@UNA.AC.CR", "Password123").id)
        assertFailsWith<AuthException> { service.login(user.email, "Incorrecta123") }
        assertFailsWith<AuthException> { service.login("no-existe@una.ac.cr", "Password123") }
    }

    /** La suspensión impide autenticarse incluso con la contraseña correcta. */
    @Test
    fun `cuenta suspendida no puede entrar`() {
        val user = service.register("Ana", "Mora", "suspendida@una.ac.cr", "Password123")
        user.enabled = false
        users.saveAndFlush(user)
        assertFailsWith<AuthException> { service.login(user.email, "Password123") }
    }

    /** Rechaza correos duplicados y claves que exceden el límite real en bytes. */
    @Test
    fun `rechaza duplicado y clave UTF8 demasiado larga`() {
        service.register("Ana", "Mora", "duplicate@una.ac.cr", "Password123")
        assertFailsWith<EmailAlreadyExistsException> {
            service.register("Otra", "Persona", "DUPLICATE@una.ac.cr", "Password123")
        }
        assertFailsWith<InputException> {
            service.register("Ana", "Mora", "bytes@una.ac.cr", "á".repeat(37))
        }
    }

    /** Los registros heredados en texto plano no tienen compatibilidad silenciosa. */
    @Test
    fun `rechaza contraseña histórica en texto plano`() {
        val user = service.register("Ana", "Mora", "legacy@una.ac.cr", "Password123")
        user.password = "Password123"
        users.saveAndFlush(user)
        assertFailsWith<AuthException> { service.login(user.email, "Password123") }
    }
}
