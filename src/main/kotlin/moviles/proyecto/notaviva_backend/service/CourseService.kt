package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.*
import moviles.proyecto.notaviva_backend.exception.*
import moviles.proyecto.notaviva_backend.repository.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Gestiona cursos privados y su progreso; el actor se obtiene del JWT en el Controller. */
@Service
@Transactional(readOnly = true)
class CourseService(
    private val courseRepository: CourseRepository,
    private val courseProgressRepository: CourseProgressRepository,
    private val users: UserRepository,
    private val access: CourseAccessService
) {
    /** @return Cursos visibles al usuario; query filtra esta lista, no una lista global. */
    fun findMyCourses(userId: Long, query: String? = null): List<Course> {
        val term = query?.trim().orEmpty()
        return courseRepository.findVisibleTo(userId).filter { term.isEmpty() || it.name.contains(term, ignoreCase = true) }
    }

    /** @return Curso accesible al actor. */
    fun findOne(courseId: Long, actorId: Long): Course = access.requireReadable(courseId, actorId)

    /** @return Curso creado y matrícula del creador con cobertura inicial de cero. */
    @Transactional
    fun create(name: String, actorId: Long): Course {
        val owner = users.findById(actorId).orElseThrow { MissingResourceException("Usuario no encontrado") }
        val course = courseRepository.saveAndFlush(Course(name = validName(name), createdBy = owner,
            enrolledUsers = mutableSetOf(owner)))
        courseProgressRepository.save(CourseProgress(id = CourseProgressId(course.id, owner.id),
            course = course, user = owner, coveragePercent = 0))
        return course
    }

    /** Renombra el curso del creador. @return Curso actualizado. */
    @Transactional
    fun rename(courseId: Long, name: String, actorId: Long): Course {
        val course = access.requireOwner(courseId, actorId)
        course.name = validName(name)
        return courseRepository.save(course)
    }

    /** @return Progreso real del usuario; no usa puntuaciones de quiz como cobertura. */
    fun findProgress(userId: Long): List<CourseProgress> {
        val visible = courseRepository.findVisibleTo(userId).map { it.id }.toSet()
        return courseProgressRepository.findByUserId(userId).filter { it.id.courseId in visible }
    }

    /** @return Progreso en el curso visible o cero si todavía no existe caché para el actor. */
    fun findCourseProgress(courseId: Long, actorId: Long): CourseProgress {
        val course = access.requireReadable(courseId, actorId)
        return courseProgressRepository.findByCourseIdAndUserId(courseId, actorId).orElseGet {
            CourseProgress(id = CourseProgressId(courseId, actorId), course = course, coveragePercent = 0)
        }
    }

    /** Valida nombre también para llamadas que no procedan de un Controller. */
    private fun validName(name: String): String {
        val value = name.trim()
        if (value.isEmpty() || value.length > 120) throw InputException("El nombre debe tener entre 1 y 120 caracteres")
        return value
    }
}
