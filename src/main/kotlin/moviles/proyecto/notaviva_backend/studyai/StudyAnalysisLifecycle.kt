package moviles.proyecto.notaviva_backend.studyai

import moviles.proyecto.notaviva_backend.repository.NoteRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/** Se invoca dentro de una transacción que ya tomó el candado del curso.
 * No borra análisis ni apuntes completados. PROCESSING vence después de 5 minutos.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class StudyAnalysisLifecycle(
    private val analyses: StudyAnalysisRepository,
    private val notes: NoteRepository,
    private val entityManager: EntityManager
) {
    fun expire(courseId: Long) {
        val cutoff = Instant.now().minusSeconds(300)
        analyses.findByCourseIdAndStatus(courseId, AnalysisStatus.PROCESSING)
            .onEach { entityManager.refresh(it) }
            .filter { it.status == AnalysisStatus.PROCESSING && it.createdAt.isBefore(cutoff) }.forEach {
                it.status = AnalysisStatus.FAILED
                it.failureMessage = "La operación anterior no terminó. Puede enviar un nuevo análisis."
                detachEmptyNote(it)
            }
        analyses.flush()
    }

    fun detachEmptyNote(analysis: StudyAnalysis) {
        val note = analysis.note ?: return
        if (note.content.isBlank() && note.imagesJson.isEmpty() && note.gapsJson.isEmpty()) {
            analysis.note = null
            analyses.saveAndFlush(analysis)
            notes.delete(note)
        }
    }
}
