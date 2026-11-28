package moviles.proyecto.notaviva_backend.studyai

import moviles.proyecto.notaviva_backend.service.TopicService
import org.springframework.stereotype.Service

/** Orquesta autorización, persistencia y proveedor sin transacción larga. */
@Service
class StudyAiService(
    private val topics: TopicService,
    private val store: StudyAnalysisStore,
    private val gateway: StudyAiGateway,
    private val budget: AiBudget? = null
) {
    /** Elimina un análisis propio y recalcula el progreso del curso. */
    fun delete(analysisId: Long, actorId: Long) = store.delete(analysisId, actorId)

    fun analyze(
        courseId: Long,
        actorId: Long,
        title: String,
        images: List<StudyImage>
    ): AnalysisView {
        val cleanTitle = title.trim()

        if (courseId <= 0 || cleanTitle.length !in 1..120) {
            throw StudyFailure(
                StudyFailureKind.BAD_INPUT,
                "Indique un curso válido y un título de 1 a 120 caracteres"
            )
        }

        StudyAiPolicy.validateImages(images)

        // TopicService también verifica acceso al curso.
        val snapshot = topics.findByCourse(courseId, actorId).map {
            TopicSnapshot(it.id, it.name) }

        if (snapshot.isEmpty() || snapshot.size > 100) {
            throw StudyFailure(
                StudyFailureKind.BAD_INPUT,
                "El curso debe tener entre 1 y 100 temas"
            )
        }

        gateway.ensureConfigured()

        val pending = store.begin(
            courseId,
            actorId,
            cleanTitle,
            snapshot
        )

        try {
            val output = budget?.execute(actorId) { gateway.analyze(images, snapshot) } ?: gateway.analyze(images, snapshot)
            return store.complete(pending.id, actorId, output)
        } catch (error: Exception) {
            // No oculta el error original si falla el registro del estado.
            runCatching { store.fail(pending.id, actorId) }
            throw error
        }
    }

    fun findOne(
        analysisId: Long,
        actorId: Long
    ): AnalysisView {
        return store.findOne(analysisId, actorId)
    }

    fun findByCourse(
        courseId: Long,
        actorId: Long,
        page: Int
    ): List<AnalysisView> {
        return store.findByCourse(courseId, actorId, page)
    }

    fun reinforce(
        analysisId: Long,
        actorId: Long,
        topicId: Long
    ): ReinforcementOutput {
        val analysis = store.findOne(analysisId, actorId)
        val result = analysis.result

        if (analysis.status != AnalysisStatus.COMPLETED ||
            result == null
        ) {
            throw StudyFailure(
                StudyFailureKind.CONFLICT,
                "Primero debe completar el análisis"
            )
        }

        if (topicId !in result.missingTopicIds) {
            throw StudyFailure(
                StudyFailureKind.BAD_INPUT,
                "Seleccione un tema faltante de este análisis"
            )
        }

        // Reutiliza el resultado guardado para evitar otra llamada de pago.
        analysis.reinforcements.firstOrNull {
            it.topicId == topicId
        }?.let { return it }

        val topic = analysis.topics.firstOrNull {
            it.id == topicId
        } ?: throw StudyFailure(
            StudyFailureKind.CONFLICT,
            "El tema no pertenece al temario analizado"
        )

        val operation = {
            val reinforcement = gateway.reinforce(topic)
            store.saveReinforcement(analysisId, actorId, reinforcement)
            reinforcement
        }
        return budget?.execute(actorId, operation) ?: operation()
    }
}
