package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.entity.Course
import moviles.proyecto.notaviva_backend.entity.CourseProgress
import moviles.proyecto.notaviva_backend.entity.CourseProgressId
import moviles.proyecto.notaviva_backend.entity.User
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CourseMapperTest {

    private val mapper = CourseMapper()

    @Test
    fun `toCourseResponse usa el id del creador`() {
        val course = Course(
            id = 3, name = "Moviles", createdBy = User(id = 9),
            syllabusUrl = "http://x/s.pdf", syllabusStatus = "READY"
        )

        val dto = mapper.toCourseResponse(course)

        assertEquals(3, dto.id)
        assertEquals("Moviles", dto.name)
        assertEquals(9, dto.createdBy)
        assertEquals("http://x/s.pdf", dto.syllabusUrl)
        assertEquals("READY", dto.syllabusStatus)
    }

    @Test
    fun `toCourseResponse sin creador falla con mensaje claro`() {
        assertFailsWith<IllegalArgumentException> {
            mapper.toCourseResponse(Course(id = 1, name = "X", createdBy = null))
        }
    }

    @Test
    fun `toProgressResponse aplana la clave compuesta`() {
        val now = LocalDateTime.of(2026, 5, 1, 10, 30)
        val progress = CourseProgress(id = CourseProgressId(courseId = 4, userId = 8), coveragePercent = 65, updatedAt = now)

        val dto = mapper.toProgressResponse(progress)

        assertEquals(4, dto.courseId)
        assertEquals(8, dto.userId)
        assertEquals(65, dto.coveragePercent)
        assertEquals(now, dto.updatedAt)
    }
}
