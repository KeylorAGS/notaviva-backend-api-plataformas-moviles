package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.*
import moviles.proyecto.notaviva_backend.exception.*
import moviles.proyecto.notaviva_backend.repository.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import kotlin.test.*

/** Verifica reglas de propiedad y coherencia del temario en PostgreSQL con rollback. */
@SpringBootTest
@Transactional
class CourseTopicServiceTest {
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var courses: CourseRepository
    @Autowired lateinit var notes: NoteRepository
    @Autowired lateinit var service: CourseService
    @Autowired lateinit var topicService: TopicService

    /** Crea cursos propios con matrícula y progreso, sin permitir consultas globales. */
    @Test
    fun `crear matricula al propietario y filtra cursos privados`() {
        val owner = users.saveAndFlush(User(email = "course-owner@una.ac.cr", password = "fixture"))
        val other = users.saveAndFlush(User(email = "course-other@una.ac.cr", password = "fixture"))
        val course = service.create("  Móviles  ", owner.id)
        assertEquals("Móviles", course.name)
        assertEquals(owner.id, course.createdBy?.id)
        assertTrue(course.enrolledUsers.any { it.id == owner.id })
        assertEquals(0, service.findCourseProgress(course.id, owner.id).coveragePercent)
        assertEquals(listOf(course.id), service.findMyCourses(owner.id, "móv").map { it.id })
        assertTrue(service.findMyCourses(other.id).isEmpty())
        assertFailsWith<ResourceAccessException> { service.findOne(course.id, other.id) }
        assertFailsWith<ResourceAccessException> { service.rename(course.id, "Ajeno", other.id) }
    }

    /** Un matriculado puede leer pero solo el dueño modifica el temario. */
    @Test
    fun `matriculado lee temas sin permiso para modificarlos`() {
        val owner = users.saveAndFlush(User(email = "topic-owner@una.ac.cr", password = "fixture"))
        val member = users.saveAndFlush(User(email = "topic-member@una.ac.cr", password = "fixture"))
        val course = service.create("Curso", owner.id)
        course.enrolledUsers.add(member)
        courses.saveAndFlush(course)
        val topic = topicService.create(course.id, "JWT", owner.id)
        assertEquals(topic.id, topicService.findByCourse(course.id, member.id).single().id)
        assertFailsWith<ResourceAccessException> { topicService.rename(topic.id, "Cambio", member.id) }
        assertFailsWith<ResourceConflictException> { topicService.create(course.id, "jwt", owner.id) }
    }

    /** Con apuntes existentes no se renombran temas, pero sí se pueden agregar nuevos. */
    @Test
    fun `apuntes existentes impiden invalidar temario y JSON de brechas`() {
        val owner = users.saveAndFlush(User(email = "guard-owner@una.ac.cr", password = "fixture"))
        val course = service.create("Curso", owner.id)
        val topic = topicService.create(course.id, "JWT", owner.id)
        notes.saveAndFlush(Note(course = course, user = owner, content = "Apunte"))
        assertFailsWith<ResourceConflictException> { topicService.rename(topic.id, "Cambio", owner.id) }
        // P0: agregar temas después de analizar está permitido; renombrar no.
        assertEquals("Nuevo", topicService.create(course.id, "Nuevo", owner.id).name)
    }
}
