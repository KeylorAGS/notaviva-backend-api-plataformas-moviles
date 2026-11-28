package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.Course
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.test.context.jdbc.SqlConfig

import org.springframework.test.context.jdbc.Sql

/**
 * Prueba de unidad de la capa de repositorios (a diferencia de
 * LoadInitData, que es una prueba de integración: levanta TODO el
 * contexto de Spring Boot). @DataJpaTest solo arranca la capa JPA y los
 * repositorios — más rápido y más cerca de lo que se entiende por
 * "prueba de unidad" sobre acceso a datos.
 *
 * @AutoConfigureTestDatabase(replace = NONE): por defecto @DataJpaTest
 * intenta reemplazar el datasource por una base en memoria (H2), que el
 * proyecto no tiene agregada como dependencia. Con NONE, usa la misma
 * PostgreSQL local ya configurada en application-dev.properties — sin
 * agregar ninguna librería nueva.
 *
 * Reutiliza el mismo import-database.sql del issue #15 como datos de
 * entrada. @DataJpaTest ya es transaccional por defecto y revierte los
 * cambios al terminar cada test, así que no hace falta @Transactional
 * explícito.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql(
    scripts = ["/import-database.sql"],
    config = SqlConfig(encoding = "UTF-8")
)
class CourseRepositoryTest {

    @Autowired
    lateinit var courseRepository: CourseRepository

    @Autowired
    lateinit var userRepository: UserRepository

    @Test
    fun `findByEnrolledUsersId devuelve los cursos en los que la estudiante esta matriculada`() {
        val maria = userRepository.findByEmail("maria@una.ac.cr").orElseThrow()

        val courses = courseRepository.findByEnrolledUsersId(maria.id)

        assertEquals(2, courses.size)
        assertTrue(courses.any { it.name == "Programación de Plataformas Móviles" })
    }

    @Test
    fun `findByCreatedById devuelve los cursos creados por el admin`() {
        val admin = userRepository.findByEmail("admin@notaviva.app").orElseThrow()

        val courses = courseRepository.findByCreatedById(admin.id)

        assertEquals(2, courses.size)
    }

    @Test
    fun `insert - guarda un curso nuevo creado por el admin`() {
        val admin = userRepository.findByEmail("admin@notaviva.app").orElseThrow()

        val newCourse = Course(
            name = "Arquitectura de Software",
            createdBy = admin,
            syllabusUrl = null,
            syllabusStatus = "pending"
        )

        val saved = courseRepository.saveAndFlush(newCourse)

        assertNotEquals(0L, saved.id)
        assertEquals(3, courseRepository.findByCreatedById(admin.id).size)
    }

    @Test
    fun `update - cambia el syllabusStatus de un curso existente`() {
        val course = courseRepository.findById(1).orElseThrow()
        assertEquals("pending", course.syllabusStatus)

        course.syllabusStatus = "approved"
        course.syllabusUrl = "https://notaviva.app/syllabus/1.pdf"
        courseRepository.saveAndFlush(course)

        val reloaded = courseRepository.findById(1).orElseThrow()
        assertEquals("approved", reloaded.syllabusStatus)
        assertEquals("https://notaviva.app/syllabus/1.pdf", reloaded.syllabusUrl)
    }
}