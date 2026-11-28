package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.exception.ResourceAccessException
import moviles.proyecto.notaviva_backend.repository.NotificationRepository
import moviles.proyecto.notaviva_backend.repository.RoleRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.*

/** Avisos, estadísticas y panel admin: propiedad, rol y efectos en BD (reemplaza CommunityAccessTest). */
@SpringBootTest
@Transactional
class CommunityServicesTest {
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var roles: RoleRepository
    @Autowired lateinit var notificationsRepo: NotificationRepository
    @Autowired lateinit var notifications: NotificationService
    @Autowired lateinit var statistics: StatisticsService
    @Autowired lateinit var adminCourses: AdminCourseService
    @Autowired lateinit var courses: CourseService
    @Autowired lateinit var topics: TopicService
    @Autowired lateinit var db: JdbcTemplate

    private fun user(prefix: String, role: String? = null): User {
        val roleSet = role?.let { name ->
            mutableSetOf(roles.findByName(name).orElseGet { roles.saveAndFlush(Role(name = name)) })
        } ?: mutableSetOf()
        return users.saveAndFlush(User(email = "$prefix-${UUID.randomUUID()}@example.com", password = "fixture", roles = roleSet))
    }

    /** Un estudiante no ve ni marca avisos ajenos y no accede a métricas globales. */
    @Test
    fun `aislamiento de avisos y metricas`() {
        val a = user("a"); val b = user("b")
        val foreign = checkNotNull(db.queryForObject(
            "INSERT INTO notification(user_id,is_read,message,date) VALUES(?,false,'Privado',now()) RETURNING id", Long::class.java, b.id))
        assertTrue(notifications.page(a.id, 0, false).rows.isEmpty())
        assertFailsWith<MissingResourceException> { notifications.markRead(a.id, foreign) }
        assertFailsWith<ResourceAccessException> { statistics.forAdmin(a.id) }
        assertFailsWith<ResourceAccessException> { adminCourses.list(a.id, null, 0) }
    }

    /** El aviso de análisis es idempotente: repetir el evento no lo duplica; la lectura no escribe. */
    @Test
    fun `aviso de analisis una sola vez y filtro de no leidos`() {
        val a = user("idem")
        notifications.analysisCompleted(a.id, 999_001, "Normalización", 2)
        notifications.analysisCompleted(a.id, 999_001, "Normalización", 2)
        val page = notifications.page(a.id, 0, unreadOnly = true)
        assertEquals(1, page.rows.size)
        assertEquals(1, page.unread)
        notifications.markRead(a.id, page.rows.single().id)
        assertEquals(0, notifications.page(a.id, 0, unreadOnly = true).rows.size)
    }

    /** "Cursos" en estadísticas coincide con Mis cursos (incluye los creados). */
    @Test
    fun `estadisticas cuentan cursos creados`() {
        val owner = user("stats")
        courses.create("Curso propio", owner.id)
        assertEquals(1, statistics.forUser(owner.id).courses)
    }

    /** El admin modera un temario con temas, filtra por estado y el dueño recibe aviso. */
    @Test
    fun `admin modera temario y avisa al duenio`() {
        val admin = user("admin", "ADMIN"); val owner = user("owner")
        val course = courses.create("Bases de Datos", owner.id)
        assertFailsWith<InputException> { adminCourses.setSyllabusStatus(admin.id, course.id, "approved") }
        topics.create(course.id, "Normalización", owner.id)
        assertTrue(adminCourses.list(admin.id, "pending", 0).any { it.course.id == course.id })
        val row = adminCourses.setSyllabusStatus(admin.id, course.id, "approved")
        assertEquals("approved", row.course.syllabusStatus)
        assertEquals(1L, row.topicCount)
        assertEquals(1, notificationsRepo.countByUserIdAndIsReadFalse(owner.id))
        assertFailsWith<InputException> { adminCourses.setSyllabusStatus(admin.id, course.id, "borrado") }
    }

    /** La búsqueda trata % como texto, no como comodín. */
    @Test
    fun `busqueda literal de usuarios`() {
        val admin = user("buscador", "ADMIN")
        user("ana-unica")
        assertTrue(adminCourses.searchUsers(admin.id, "ana-unica", 0).isNotEmpty())
        assertTrue(adminCourses.searchUsers(admin.id, "%", 0).isEmpty())
    }
}
