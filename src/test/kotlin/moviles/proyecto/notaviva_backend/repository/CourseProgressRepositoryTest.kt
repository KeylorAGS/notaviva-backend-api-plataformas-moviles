package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.CourseProgress
import moviles.proyecto.notaviva_backend.entity.CourseProgressId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDateTime

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql("/import-database.sql")
class CourseProgressRepositoryTest {

    @Autowired
    lateinit var courseProgressRepository: CourseProgressRepository

    @Autowired
    lateinit var courseRepository: CourseRepository

    @Autowired
    lateinit var userRepository: UserRepository

    @Test
    fun `findByCourseIdAndUserId no encuentra una combinacion que no existe`() {
        // El seed solo tiene progreso para maria (userId 1) en ambos cursos;
        // no existe fila (courseId=1, userId=2 -- el admin).
        val found = courseProgressRepository.findByCourseIdAndUserId(1, 2)

        assertFalse(found.isPresent)
    }

    @Test
    fun `insert - guarda el progreso del admin en un curso en el que todavia no tenia registro`() {
        val course = courseRepository.findById(1).orElseThrow()
        val admin = userRepository.findByEmail("admin@notaviva.app").orElseThrow()

        val progress = CourseProgress(
            id = CourseProgressId(courseId = course.id, userId = admin.id),
            course = course,
            user = admin,
            coveragePercent = 0,
            updatedAt = LocalDateTime.now()
        )

        courseProgressRepository.saveAndFlush(progress)

        assertTrue(courseProgressRepository.findByCourseIdAndUserId(course.id, admin.id).isPresent)
    }

    @Test
    fun `update - sube el coveragePercent de un progreso existente`() {
        val existing = courseProgressRepository.findByCourseIdAndUserId(1, 1).orElseThrow()
        val previousUpdatedAt = existing.updatedAt

        existing.coveragePercent = 75
        existing.updatedAt = LocalDateTime.now()
        courseProgressRepository.saveAndFlush(existing)

        val reloaded = courseProgressRepository.findByCourseIdAndUserId(1, 1).orElseThrow()
        assertEquals(75, reloaded.coveragePercent)
        assertTrue(reloaded.updatedAt.isAfter(previousUpdatedAt))
    }
}
