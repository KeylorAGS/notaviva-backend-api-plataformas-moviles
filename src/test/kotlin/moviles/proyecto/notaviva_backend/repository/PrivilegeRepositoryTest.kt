package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.Privilege
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.test.context.jdbc.Sql

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql("/import-database.sql")
class PrivilegeRepositoryTest {

    @Autowired
    lateinit var privilegeRepository: PrivilegeRepository

    @Test
    fun `insert - guarda un privilegio nuevo`() {
        val newPrivilege = Privilege(name = "DELETE_COURSE")

        val saved = privilegeRepository.saveAndFlush(newPrivilege)

        assertNotEquals(0L, saved.id)
        assertEquals(3, privilegeRepository.findAll().size)
    }

    @Test
    fun `update - renombra un privilegio existente`() {
        val readCourse = privilegeRepository.findAll().first { it.name == "READ_COURSE" }

        readCourse.name = "VIEW_COURSE"
        privilegeRepository.saveAndFlush(readCourse)

        val reloaded = privilegeRepository.findById(readCourse.id).orElseThrow()
        assertEquals("VIEW_COURSE", reloaded.name)
    }
}
