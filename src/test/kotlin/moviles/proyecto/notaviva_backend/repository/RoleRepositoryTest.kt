package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.Role
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.test.context.jdbc.Sql

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql("/import-database.sql")
class RoleRepositoryTest {

    @Autowired
    lateinit var roleRepository: RoleRepository

    @Test
    fun `findByName no encuentra un rol que no existe`() {
        val found = roleRepository.findByName("TEACHER")

        assertFalse(found.isPresent)
    }

    @Test
    fun `insert - guarda un rol nuevo`() {
        val newRole = Role(name = "TEACHER")

        val saved = roleRepository.saveAndFlush(newRole)

        assertNotEquals(0L, saved.id)
        assertTrue(roleRepository.findByName("TEACHER").isPresent)
    }

    @Test
    fun `update - renombra un rol existente`() {
        val student = roleRepository.findByName("STUDENT").orElseThrow()

        student.name = "ESTUDIANTE"
        roleRepository.saveAndFlush(student)

        val reloaded = roleRepository.findById(student.id).orElseThrow()
        assertEquals("ESTUDIANTE", reloaded.name)
        assertFalse(roleRepository.findByName("STUDENT").isPresent)
    }
}
