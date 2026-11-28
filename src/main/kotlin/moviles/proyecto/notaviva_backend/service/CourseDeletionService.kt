package moviles.proyecto.notaviva_backend.service

import jakarta.persistence.EntityManager
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.exception.ResourceConflictException
import moviles.proyecto.notaviva_backend.repository.DataDeletionRepository
import moviles.proyecto.notaviva_backend.studyai.AnalysisStatus
import moviles.proyecto.notaviva_backend.studyai.StudyAnalysisLifecycle
import moviles.proyecto.notaviva_backend.studyai.StudyAnalysisRepository
import moviles.proyecto.notaviva_backend.studyai.StudyCourseLockRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Elimina un curso completo. Solo su creador; ser ADMIN no concede acceso a apuntes privados. */
@Service
@Transactional(readOnly = true)
class CourseDeletionService(
    private val access: CourseAccessService,
    private val courseLocks: StudyCourseLockRepository,
    private val lifecycle: StudyAnalysisLifecycle,
    private val analyses: StudyAnalysisRepository,
    private val deletion: DataDeletionRepository,
    private val entityManager: EntityManager
) {
    /**
     * Borra el curso y todo su contenido en una sola transacción. 403 si no es el creador, 404 si no existe,
     * 409 si hay un análisis en curso (se espera a que termine para no dejar trabajo huérfano).
     * @param courseId curso a eliminar. @param actorId usuario del JWT.
     */
    @Transactional
    fun delete(courseId: Long, actorId: Long) {
        access.requireOwner(courseId, actorId)
        // Mismo candado que usan los temas y los análisis: serializa contra operaciones concurrentes del curso.
        courseLocks.lock(courseId) ?: throw MissingResourceException("Curso no encontrado")
        lifecycle.expire(courseId)
        if (analyses.existsByCourseIdAndStatus(courseId, AnalysisStatus.PROCESSING)) {
            throw ResourceConflictException("Hay un análisis en curso; esperá a que termine para eliminar el curso")
        }
        deletion.deleteCourse(courseId)
        entityManager.clear()
    }
}
