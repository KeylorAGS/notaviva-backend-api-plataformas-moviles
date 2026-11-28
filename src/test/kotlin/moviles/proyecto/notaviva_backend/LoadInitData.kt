package moviles.proyecto.notaviva_backend

import moviles.proyecto.notaviva_backend.repository.CourseProgressRepository
import moviles.proyecto.notaviva_backend.repository.CourseRepository
import moviles.proyecto.notaviva_backend.repository.PrivilegeRepository
import moviles.proyecto.notaviva_backend.repository.RoleRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.annotation.Transactional

/** Verifica el fixture SQL en una transacción que se revierte; no carga datos para bootRun. */
@ActiveProfiles("test")
@SpringBootTest
@Sql("/import-database.sql")
@Transactional
class LoadInitData {

    @Autowired
    lateinit var roleRepository: RoleRepository

    @Autowired
    lateinit var privilegeRepository: PrivilegeRepository

    @Autowired
    lateinit var userRepository: UserRepository

    @Autowired
    lateinit var courseRepository: CourseRepository

    @Autowired
    lateinit var courseProgressRepository: CourseProgressRepository

    @Test
    fun `roles y privilegios se cargaron`() {
        assertEquals(2, roleRepository.findAll().size)
        assertEquals(2, privilegeRepository.findAll().size)
    }

    @Test
    fun `usuarios student y admin existen`() {
        assertEquals(2, userRepository.findAll().size)
        assertTrue(userRepository.findByEmail("maria@una.ac.cr").isPresent)
        assertTrue(userRepository.findByEmail("admin@notaviva.app").isPresent)
    }

    @Test
    fun `cursos se cargaron`() {
        assertEquals(2, courseRepository.findAll().size)
    }

    @Test
    fun `course progress se cargo para cada curso`() {
        assertEquals(2, courseProgressRepository.findAll().size)
    }
}