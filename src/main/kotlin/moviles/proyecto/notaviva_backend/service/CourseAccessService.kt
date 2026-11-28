package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Course
import moviles.proyecto.notaviva_backend.exception.*
import moviles.proyecto.notaviva_backend.repository.CourseRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Aplica propiedad y matrícula sin depender de HTTP, DTOs ni claims de roles. */
@Service
@Transactional(readOnly = true)
class CourseAccessService(private val courses: CourseRepository) {
    /** @return Curso únicamente para su creador o un estudiante matriculado. */
    fun requireReadable(courseId: Long, actorId: Long): Course {
        val course = courses.findById(courseId).orElseThrow { MissingResourceException("Curso no encontrado") }
        if (course.createdBy?.id != actorId && course.enrolledUsers.none { it.id == actorId }) {
            throw ResourceAccessException("No tiene acceso a este curso")
        }
        return course
    }

    /** @return Curso únicamente para su creador; ser ADMIN no concede acceso a apuntes privados. */
    fun requireOwner(courseId: Long, actorId: Long): Course {
        val course = requireReadable(courseId, actorId)
        if (course.createdBy?.id != actorId) throw ResourceAccessException("Solo el creador puede modificar el curso")
        return course
    }
}
