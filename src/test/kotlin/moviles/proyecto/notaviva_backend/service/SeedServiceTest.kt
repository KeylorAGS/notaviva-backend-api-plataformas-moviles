package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.config.SeedProperties
import moviles.proyecto.notaviva_backend.repository.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import kotlin.test.*

/** Verifica idempotencia y que los datos iniciales se guardan con BCrypt. */
@SpringBootTest
@Transactional
class SeedServiceTest {
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var privileges: PrivilegeRepository
    @Autowired lateinit var courses: CourseRepository
    @Autowired lateinit var progress: CourseProgressRepository
    @Autowired lateinit var topics: TopicRepository
    @Autowired lateinit var encoder: PasswordEncoder

    /** Una segunda carga no duplica cursos ni cambia la contraseña inicial. */
    @Test
    fun `carga dos veces sin duplicar ni restablecer cuentas`() {
        val settings = SeedProperties(adminEnabled = true, adminEmail = "seed-admin@una.ac.cr",
            adminPassword = "AdminTest123", demoEnabled = true, demoEmail = "seed-student@una.ac.cr",
            demoPassword = "StudentTest123")
        val service = SeedService(users, roles, privileges, courses, progress, topics, encoder, settings)
        service.initialize()
        val first = users.findByEmail(settings.demoEmail).orElseThrow()
        val id = first.id
        val hash = first.password
        assertNotEquals(settings.demoPassword, hash)
        assertTrue(encoder.matches(settings.demoPassword, hash))
        settings.demoPassword = "OtraClave123"
        service.initialize()
        assertEquals(2L, users.count())
        assertEquals(1L, courses.count())
        assertEquals(1L, topics.count())
        assertEquals(1L, progress.count())
        val reloaded = users.findByEmail(settings.demoEmail).orElseThrow()
        assertEquals(id, reloaded.id)
        assertEquals(hash, reloaded.password)
        assertTrue(encoder.matches("StudentTest123", reloaded.password))
    }
}
