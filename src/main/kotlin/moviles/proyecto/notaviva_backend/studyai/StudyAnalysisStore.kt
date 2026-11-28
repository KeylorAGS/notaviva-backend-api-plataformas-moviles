package moviles.proyecto.notaviva_backend.studyai

import jakarta.persistence.EntityManager
import moviles.proyecto.notaviva_backend.entity.Note
import moviles.proyecto.notaviva_backend.entity.NoteImage
import moviles.proyecto.notaviva_backend.entity.TopicCoverage
import moviles.proyecto.notaviva_backend.entity.CourseProgress
import moviles.proyecto.notaviva_backend.entity.CourseProgressId
import moviles.proyecto.notaviva_backend.repository.CourseProgressRepository
import moviles.proyecto.notaviva_backend.repository.TopicRepository
import java.time.LocalDateTime
import moviles.proyecto.notaviva_backend.repository.NoteRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import moviles.proyecto.notaviva_backend.service.CourseService
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Resultado interno independiente de la entidad JPA. */
data class AnalysisView(
    val id: Long,
    val noteId: Long?,
    val courseId: Long,
    val title: String,
    val status: AnalysisStatus,
    val topics: List<TopicSnapshot>,
    val result: AnalysisOutput?,
    val reinforcements: List<ReinforcementOutput>,
    val failureMessage: String?,
    val createdAt: String
)

/** Transacciones cortas; nunca llama a Gemini dentro de una transacción. */
@Service
class StudyAnalysisStore(
    private val analyses: StudyAnalysisRepository,
    private val notes: NoteRepository,
    private val users: UserRepository,
    private val courses: CourseService,
    private val progress: CourseProgressRepository,
    private val topics: TopicRepository,
    private val locks: StudyProgressLockRepository,
    private val courseLocks: StudyCourseLockRepository,
    private val lifecycle: StudyAnalysisLifecycle,
    private val entityManager: EntityManager,
    private val notifications: moviles.proyecto.notaviva_backend.service.NotificationService,
    private val deletion: moviles.proyecto.notaviva_backend.repository.DataDeletionRepository
) {
    @Transactional
    fun begin(
        courseId: Long,
        actorId: Long,
        title: String,
        topics: List<TopicSnapshot>
    ): AnalysisView {
        val course = courses.findOne(courseId, actorId)
        val user = users.findById(actorId).orElseThrow {
            StudyFailure(StudyFailureKind.NOT_FOUND, "Usuario no encontrado")
        }

        courseLocks.lock(courseId) ?: throw StudyFailure(StudyFailureKind.NOT_FOUND, "Curso no encontrado")
        lifecycle.expire(courseId)
        // Relee el temario dentro del mismo candado usado por TopicService.
        val currentSnapshot = courseLocks.snapshot(courseId)
        if (currentSnapshot != topics) throw StudyFailure(StudyFailureKind.CONFLICT, "El temario cambió; vuelva a analizar")
        if (currentSnapshot.isEmpty() || currentSnapshot.size > 100)
            throw StudyFailure(StudyFailureKind.BAD_INPUT, "El curso debe tener entre 1 y 100 temas")

        return view(
            analyses.saveAndFlush(
                StudyAnalysis(
                    note = null,
                    courseId = courseId,
                    ownerId = actorId,
                    title = title,
                    topicSnapshot = topics
                )
            )
        )
    }

    @Transactional
    fun complete(
        analysisId: Long,
        actorId: Long,
        output: AnalysisOutput
    ): AnalysisView {
        val initial = requireOwned(analysisId, actorId)
        courseLocks.lock(initial.courseId) ?: throw StudyFailure(StudyFailureKind.NOT_FOUND, "Curso no encontrado")
        entityManager.refresh(initial)
        lifecycle.expire(initial.courseId)
        locks.lockById(actorId).orElseThrow {
            StudyFailure(StudyFailureKind.NOT_FOUND, "Usuario no encontrado")
        }
        val analysis = requireOwned(analysisId, actorId)
        validateOutput(analysis, output)

        if (analysis.status != AnalysisStatus.PROCESSING) {
            throw StudyFailure(
                StudyFailureKind.CONFLICT,
                "El análisis ya terminó"
            )
        }

        val note = analysis.note ?: notes.save(Note(
            course = courses.findOne(analysis.courseId, actorId),
            user = users.findById(actorId).orElseThrow { StudyFailure(StudyFailureKind.NOT_FOUND, "Usuario no encontrado") },
            content = ""
        )).also { analysis.note = it }
        note.content = output.pages.joinToString("\n\n") {
            "Página ${it.number}\n${it.text}"
        }

        note.imagesJson = output.pages.map {
            // No se inventa una URL: las imágenes aún no se almacenan.
            NoteImage(url = "", order = it.number, transcription = it.text)
        }
        val coveredIds = output.coveredTopics.map { it.topicId }.toSet()
        note.gapsJson = analysis.topicSnapshot.map {
            TopicCoverage(topicId = it.id, covered = it.id in coveredIds)
        }
        analysis.result = output
        analysis.status = AnalysisStatus.COMPLETED
        analysis.failureMessage = null

        analyses.saveAndFlush(analysis)
        updateCourseProgress(analysis)
        // Aviso en la MISMA transacción: si el análisis se guarda, el aviso también (y una sola vez).
        notifications.analysisCompleted(actorId, analysis.id, analysis.title, output.missingTopicIds.size)
        return view(analysis)
    }

    /**
     * Elimina un análisis propio con sus prácticas, borradores, aviso y apunte, y recalcula el progreso del curso
     * con los análisis que quedan. 404 si no es suyo (no se revela), 409 si todavía está en proceso.
     */
    @Transactional
    fun delete(analysisId: Long, actorId: Long) {
        val analysis = requireOwned(analysisId, actorId)
        val courseId = analysis.courseId
        courseLocks.lock(courseId) ?: throw StudyFailure(StudyFailureKind.NOT_FOUND, "Curso no encontrado")
        entityManager.refresh(analysis)
        lifecycle.expire(courseId)
        if (analysis.status == AnalysisStatus.PROCESSING) {
            throw StudyFailure(StudyFailureKind.CONFLICT, "El análisis sigue en proceso; esperá a que termine para eliminarlo")
        }
        deletion.deleteAnalysis(analysisId)
        entityManager.clear()
        recalculateProgress(courseId, actorId)
    }

    /** Recalcula la caché de cobertura con la unión de los análisis completos que quedan (puede bajar a 0). */
    private fun recalculateProgress(courseId: Long, ownerId: Long) {
        val cache = progress.findByCourseIdAndUserId(courseId, ownerId).orElse(null) ?: return
        val currentTopics = topics.findByCourseIdOrderByIdAsc(courseId).map { it.id }.toSet()
        val covered = analyses.findByOwnerIdAndCourseIdAndStatus(ownerId, courseId, AnalysisStatus.COMPLETED)
            .flatMap { row -> row.result?.coveredTopics.orEmpty().map { it.topicId } }
        cache.coveragePercent = CoverageCalculator.percentage(currentTopics, covered)
        cache.updatedAt = LocalDateTime.now()
        progress.saveAndFlush(cache)
    }

    @Transactional
    fun fail(analysisId: Long, actorId: Long) {
        val analysis = requireOwned(analysisId, actorId)
        courseLocks.lock(analysis.courseId) ?: throw StudyFailure(StudyFailureKind.NOT_FOUND, "Curso no encontrado")
        entityManager.refresh(analysis)

        if (analysis.status == AnalysisStatus.PROCESSING) {
            analysis.status = AnalysisStatus.FAILED
            analysis.failureMessage =
                "No se pudo completar el análisis. Puede enviar una nueva solicitud."
            lifecycle.detachEmptyNote(analysis)
            analyses.saveAndFlush(analysis)
        }
    }

    @Transactional
    fun findOne(analysisId: Long, actorId: Long): AnalysisView {
        val analysis = requireOwned(analysisId, actorId)
        courseLocks.lock(analysis.courseId) ?: throw StudyFailure(StudyFailureKind.NOT_FOUND, "Curso no encontrado")
        entityManager.refresh(analysis)
        lifecycle.expire(analysis.courseId)
        return view(analysis)
    }

    @Transactional
    fun findByCourse(
        courseId: Long,
        actorId: Long,
        page: Int
    ): List<AnalysisView> {
        if (page !in 0..10000) {
            throw StudyFailure(
                StudyFailureKind.BAD_INPUT,
                "La página debe estar entre 0 y 10000"
            )
        }

        courses.findOne(courseId, actorId)
        courseLocks.lock(courseId) ?: throw StudyFailure(StudyFailureKind.NOT_FOUND, "Curso no encontrado")
        lifecycle.expire(courseId)

        return analyses.findByOwnerIdAndCourseIdOrderByIdDesc(
            actorId,
            courseId,
            PageRequest.of(page, 20)
        ).map(::view)
    }

    @Transactional
    fun saveReinforcement(
        analysisId: Long,
        actorId: Long,
        output: ReinforcementOutput
    ): AnalysisView {
        val analysis = requireOwned(analysisId, actorId)
        val result = analysis.result ?: throw StudyFailure(
            StudyFailureKind.CONFLICT,
            "El análisis todavía no tiene resultados"
        )

        if (analysis.status != AnalysisStatus.COMPLETED ||
            output.topicId !in result.missingTopicIds
        ) {
            throw StudyFailure(
                StudyFailureKind.CONFLICT,
                "El tema no pertenece a los faltantes de este análisis"
            )
        }

        analysis.reinforcements =
            analysis.reinforcements.filterNot {
                it.topicId == output.topicId
            } + output

        return view(analyses.saveAndFlush(analysis))
    }

    /** Verifica coherencia antes de modificar Note o su caché. */
    private fun validateOutput(analysis: StudyAnalysis, output: AnalysisOutput) {
        val ids = analysis.topicSnapshot.map { it.id }.toSet()
        val covered = output.coveredTopics.map { it.topicId }
        val missing = ids - covered.toSet()
        val pagesOk = output.pages.size in 1..3 && output.pages.withIndex().all {
            it.value.number == it.index + 1 && it.value.text.isNotBlank()
        }
        if (!pagesOk || ids.isEmpty() || covered.size != covered.toSet().size ||
            covered.any { it !in ids } ||
            output.missingTopicIds.size != output.missingTopicIds.toSet().size ||
            output.missingTopicIds.toSet() != missing ||
            output.coveragePercent != CoverageCalculator.percentage(ids, covered)) {
            throw StudyFailure(StudyFailureKind.CONFLICT, "Resultado de análisis inconsistente")
        }
    }

    /** Actualiza la caché con la unión de los análisis completos del actor. */
    private fun updateCourseProgress(analysis: StudyAnalysis) {
        val currentTopics = topics.findByCourseIdOrderByIdAsc(analysis.courseId)
            .map { it.id }.toSet()
        val completed = analyses.findByOwnerIdAndCourseIdAndStatus(
            analysis.ownerId, analysis.courseId, AnalysisStatus.COMPLETED
        )
        val covered = completed.flatMap { row ->
            row.result?.coveredTopics.orEmpty().map { it.topicId }
        }
        val cache = progress.findByCourseIdAndUserId(analysis.courseId, analysis.ownerId)
            .orElseGet {
                CourseProgress(
                    id = CourseProgressId(analysis.courseId, analysis.ownerId),
                    course = checkNotNull(analysis.note).course, user = checkNotNull(analysis.note).user
                )
            }
        cache.coveragePercent = CoverageCalculator.percentage(currentTopics, covered)
        cache.updatedAt = LocalDateTime.now()
        progress.saveAndFlush(cache)
    }

    private fun requireOwned(
        analysisId: Long,
        actorId: Long
    ): StudyAnalysis {
        val analysis = analyses.findById(analysisId).orElseThrow {
            StudyFailure(
                StudyFailureKind.NOT_FOUND,
                "Análisis no encontrado"
            )
        }

        // Devuelve 404 para no revelar análisis de otras personas.
        if (analysis.ownerId != actorId) {
            throw StudyFailure(
                StudyFailureKind.NOT_FOUND,
                "Análisis no encontrado"
            )
        }

        courses.findOne(analysis.courseId, actorId)
        return analysis
    }

    private fun view(analysis: StudyAnalysis): AnalysisView {
        return AnalysisView(
            id = analysis.id,
            noteId = analysis.note?.id,
            courseId = analysis.courseId,
            title = analysis.title,
            status = analysis.status,
            topics = analysis.topicSnapshot.toList(),
            result = analysis.result,
            reinforcements = analysis.reinforcements.toList(),
            failureMessage = analysis.failureMessage,
            createdAt = analysis.createdAt.toString()
        )
    }
}
