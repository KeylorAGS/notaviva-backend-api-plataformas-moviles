package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.User
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDateTime

/**
 * Mismo patrón que CourseRepositoryTest: @DataJpaTest + base Postgres real
 * (replace = NONE) + import-database.sql como datos de entrada.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql("/import-database.sql")
class UserRepositoryTest {

    @Autowired
    lateinit var userRepository: UserRepository

    @Test
    fun `findByEmail no encuentra un correo que no existe`() {
        val found = userRepository.findByEmail("no-existe@una.ac.cr")

        assertFalse(found.isPresent)
    }

    @Test
    fun `insert - guarda un usuario nuevo y le asigna un id`() {
        val newUser = User(
            email = "carlos@una.ac.cr",
            password = "test1234",
            firstName = "Carlos",
            lastName = "Jiménez",
            enabled = true,
            tokenExpired = false,
            createDate = LocalDateTime.now()
        )

        val saved = userRepository.saveAndFlush(newUser)

        assertNotEquals(0L, saved.id)
        assertTrue(userRepository.findByEmail("carlos@una.ac.cr").isPresent)
    }

    @Test
    fun `update - modifica el nombre de un usuario existente`() {
        val maria = userRepository.findByEmail("maria@una.ac.cr").orElseThrow()

        maria.firstName = "María José"
        userRepository.saveAndFlush(maria)

        val reloaded = userRepository.findById(maria.id).orElseThrow()
        assertEquals("María José", reloaded.firstName)
    }

    @Test
    fun `update - deshabilitar un usuario persiste el cambio`() {
        val admin = userRepository.findByEmail("admin@notaviva.app").orElseThrow()
        assertTrue(admin.enabled)

        admin.enabled = false
        userRepository.saveAndFlush(admin)

        val reloaded = userRepository.findById(admin.id).orElseThrow()
        assertFalse(reloaded.enabled)
    }
}
