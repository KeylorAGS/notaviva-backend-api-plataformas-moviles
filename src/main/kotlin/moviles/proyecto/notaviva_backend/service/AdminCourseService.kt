package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Course
import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.repository.CourseRepository
import moviles.proyecto.notaviva_backend.repository.TopicRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Resultado de servicio: curso + cantidad de temas. */
data class AdminCourseRow(val course: Course, val topicCount: Long)

/** Moderación de temarios (syllabus_status) y búsqueda de usuarios del panel admin. */
@Service
@Transactional(readOnly = true)
class AdminCourseService(
    private val courses: CourseRepository,
    private val topics: TopicRepository,
    private val users: UserRepository,
    private val admin: AdminAccessService,
    private val notifications: NotificationService
) {
    /** @param status filtro opcional (query param). @param page desde 0. @return cursos con su cantidad de temas. */
    fun list(actorId: Long, status: String?, page: Int): List<AdminCourseRow> {
        admin.requireAdmin(actorId)
        if (page !in 0..10000) throw InputException("Página inválida")
        val request = PageRequest.of(page, PAGE_SIZE)
        val rows = if (status.isNullOrBlank()) courses.findAllByOrderByIdAsc(request)
            else courses.findBySyllabusStatusOrderByIdAsc(validStatus(status), request)
        return rows.map { AdminCourseRow(it, topics.countByCourseId(it.id)) }
    }

    /** Aprueba, rechaza o devuelve a revisión un temario y avisa al dueño. @return fila actualizada. */
    @Transactional
    fun setSyllabusStatus(actorId: Long, courseId: Long, status: String): AdminCourseRow {
        admin.requireAdmin(actorId)
        val course = courses.findById(courseId).orElseThrow { MissingResourceException("Curso no encontrado") }
        val next = validStatus(status)
        if (next != "pending" && topics.countByCourseId(courseId) == 0L)
            throw InputException("No se puede moderar un curso sin temas")
        course.syllabusStatus = next
        courses.save(course)
        course.createdBy?.let { owner -> notifications.syllabusModerated(owner.id, course.id, course.name, next) }
        return AdminCourseRow(course, topics.countByCourseId(courseId))
    }

    /** Búsqueda literal por nombre o correo (%, _ no son comodines). @return cuentas con roles cargados. */
    fun searchUsers(actorId: Long, query: String, page: Int): List<User> {
        admin.requireAdmin(actorId)
        if (query.length > 100 || page !in 0..10000) throw InputException("Búsqueda inválida")
        val escaped = query.trim().lowercase().replace("!", "!!").replace("%", "!%").replace("_", "!_")
        return users.search("%$escaped%", PageRequest.of(page, PAGE_SIZE)).onEach { it.roles.size }
    }

    /** Estados permitidos por el ER (syllabus_status varchar(50)). */
    private fun validStatus(value: String): String {
        val normalized = value.trim().lowercase()
        if (normalized !in setOf("pending", "approved", "rejected")) throw InputException("Estado inválido: use pending, approved o rejected")
        return normalized
    }

    private companion object { const val PAGE_SIZE = 20 }
}
