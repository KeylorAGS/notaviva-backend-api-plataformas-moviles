package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Topic
import moviles.proyecto.notaviva_backend.exception.*
import moviles.proyecto.notaviva_backend.repository.*
import org.springframework.stereotype.Service
import moviles.proyecto.notaviva_backend.studyai.*
import org.springframework.transaction.annotation.Transactional

/** Mantiene el temario manual que servirá de referencia al análisis de IA. */
@Service
@Transactional(readOnly = true)
class TopicService(private val topics: TopicRepository, private val access: CourseAccessService,
    private val notes: StudyGuardRepository, private val quizzes: QuizRepository,
    private val analyses: StudyAnalysisRepository,
    private val courseLocks: StudyCourseLockRepository,
    private val lifecycle: StudyAnalysisLifecycle) {
    /** @return Temas solo para un usuario con acceso al curso. */
    fun findByCourse(courseId: Long, actorId: Long): List<Topic> {
        access.requireReadable(courseId, actorId)
        return topics.findByCourseIdOrderByIdAsc(courseId)
    }

    /** @return Tema individual si el actor puede leer el curso al que pertenece. */
    fun findOne(topicId: Long, actorId: Long): Topic {
        val topic = topics.findById(topicId).orElseThrow { MissingResourceException("Tema no encontrado") }
        access.requireReadable(checkNotNull(topic.course).id, actorId)
        return topic
    }

    /** @return Tema creado por el dueño del curso antes de procesar apuntes. */
    @Transactional
    fun create(courseId: Long, name: String, actorId: Long): Topic {
        val course = access.requireOwner(courseId, actorId)
        courseLocks.lock(courseId) ?: throw MissingResourceException("Curso no encontrado")
        lifecycle.expire(courseId)
        // Agregar un tema no invalida análisis previos (cada uno guarda su snapshot); solo se bloquea
        // mientras hay un análisis en curso. Renombrar sí sigue bloqueado tras analizar.
        ensureNoActiveAnalysis(courseId)
        val normalized = validName(name)
        if (topics.findByCourseIdOrderByIdAsc(courseId).size >= 100)
            throw InputException("El curso admite como máximo 100 temas")
        if (topics.findByCourseIdOrderByIdAsc(courseId).any { it.name.equals(normalized, true) }) {
            throw ResourceConflictException("Ya existe un tema con ese nombre")
        }
        return topics.saveAndFlush(Topic(course = course, name = normalized))
    }

    /** @return Tema renombrado; evita dejar análisis, quizzes o tarjetas desactualizados. */
    @Transactional
    fun rename(topicId: Long, name: String, actorId: Long): Topic {
        val topic = topics.findById(topicId).orElseThrow { MissingResourceException("Tema no encontrado") }
        val courseId = checkNotNull(topic.course).id
        access.requireOwner(courseId, actorId)
        courseLocks.lock(courseId) ?: throw MissingResourceException("Curso no encontrado")
        lifecycle.expire(courseId)
        ensureEditable(courseId)
        if (quizzes.findByTopicIdOrderByGeneratedAtDesc(topicId).isNotEmpty() || topic.flashcardsJson.isNotEmpty()) {
            throw ResourceConflictException("El tema ya tiene material de refuerzo; requiere regeneración controlada")
        }
        val normalized = validName(name)
        if (topics.findByCourseIdOrderByIdAsc(courseId).size >= 100)
            throw InputException("El curso admite como máximo 100 temas")
        if (topics.findByCourseIdOrderByIdAsc(courseId).any { it.id != topicId && it.name.equals(normalized, true) }) {
            throw ResourceConflictException("Ya existe un tema con ese nombre")
        }
        topic.name = normalized
        return topics.save(topic)
    }

    /**
     * Elimina un tema solo si el curso todavía no tiene apuntes ni material de refuerzo (mismas razones que renombrar:
     * un análisis guarda el temario con el que se hizo). 404 si no existe, 403 si no es el creador, 409 si ya hay apuntes.
     */
    @Transactional
    fun delete(topicId: Long, actorId: Long) {
        val topic = topics.findById(topicId).orElseThrow { MissingResourceException("Tema no encontrado") }
        val courseId = checkNotNull(topic.course).id
        access.requireOwner(courseId, actorId)
        courseLocks.lock(courseId) ?: throw MissingResourceException("Curso no encontrado")
        lifecycle.expire(courseId)
        ensureEditable(courseId, "El curso ya tiene apuntes; para cambiar el temario eliminá primero esos análisis o el curso")
        if (quizzes.findByTopicIdOrderByGeneratedAtDesc(topicId).isNotEmpty() || topic.flashcardsJson.isNotEmpty()) {
            throw ResourceConflictException("El tema ya tiene material de refuerzo; no se puede eliminar")
        }
        topics.delete(topic)
        topics.flush()
    }

    /** Impide agregar temas mientras un análisis usa el snapshot actual. */
    private fun ensureNoActiveAnalysis(courseId: Long) {
        if (analyses.existsByCourseIdAndStatus(courseId, AnalysisStatus.PROCESSING))
            throw ResourceConflictException("Hay un análisis en curso; esperá a que termine para agregar temas")
    }

    /** Impide renombrar un tema ya usado: cambiaría el significado de análisis y quizzes previos. */
    private fun ensureEditable(courseId: Long, message: String = "El curso ya tiene apuntes; el temario requiere reanálisis") {
        if (analyses.existsByCourseIdAndStatus(courseId, AnalysisStatus.COMPLETED) ||
            analyses.existsByCourseIdAndStatus(courseId, AnalysisStatus.PROCESSING) ||
            notes.hasContentOutsideFailedAnalysis(courseId)) throw ResourceConflictException(message)
    }

    /** Valida el nombre en la capa de negocio. */
    private fun validName(name: String): String {
        val value = name.trim()
        if (value.isEmpty() || value.length > 120) throw InputException("El tema debe tener entre 1 y 120 caracteres")
        return value
    }
}
