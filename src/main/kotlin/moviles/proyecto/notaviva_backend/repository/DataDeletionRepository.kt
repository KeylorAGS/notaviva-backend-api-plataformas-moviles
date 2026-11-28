package moviles.proyecto.notaviva_backend.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/**
 * Borrado en cascada EXPLÍCITO por SQL. Varias relaciones del modelo (generadas por JPA) no tienen
 * ON DELETE CASCADE, así que el orden importa: primero lo que referencia, al final lo referenciado.
 * Todos los métodos deben llamarse dentro de una transacción que abre el servicio: si algo falla, no se borra nada.
 */
@Repository
class DataDeletionRepository(private val db: JdbcTemplate) {

    /** Elimina un curso y todo lo que cuelga de él. @param courseId curso a eliminar. */
    fun deleteCourse(courseId: Long) {
        // Prácticas: referencian análisis, tema, quiz y resultado.
        db.update("""DELETE FROM study_attempt
            WHERE analysis_id IN (SELECT id FROM study_ai_analysis WHERE course_id = ?)
               OR topic_id IN (SELECT id FROM topic WHERE course_id = ?)""", courseId, courseId)
        db.update("DELETE FROM quiz_result WHERE quiz_id IN (SELECT id FROM quiz WHERE topic_id IN (SELECT id FROM topic WHERE course_id = ?))", courseId)
        db.update("DELETE FROM quiz WHERE topic_id IN (SELECT id FROM topic WHERE course_id = ?)", courseId)
        // Borradores (sus imágenes caen por ON DELETE CASCADE) y avisos de los análisis del curso.
        db.update("DELETE FROM study_draft WHERE course_id = ?", courseId)
        db.update("DELETE FROM notification WHERE source_key IN (SELECT 'analysis-' || id FROM study_ai_analysis WHERE course_id = ?)", courseId)
        // El análisis apunta al apunte: primero los análisis.
        db.update("DELETE FROM study_ai_analysis WHERE course_id = ?", courseId)
        db.update("DELETE FROM note WHERE course_id = ?", courseId)
        db.update("DELETE FROM topic WHERE course_id = ?", courseId)
        db.update("DELETE FROM course_progress WHERE course_id = ?", courseId)
        db.update("DELETE FROM course_user WHERE course_id = ?", courseId)
        db.update("DELETE FROM courses WHERE id = ?", courseId)
    }

    /**
     * Elimina un análisis con sus prácticas (y los quizzes y resultados de cada una), borradores con fotos,
     * aviso y apunte. @param analysisId análisis a eliminar.
     */
    fun deleteAnalysis(analysisId: Long) {
        // Cada práctica tiene su propio quiz y, al terminar, su resultado.
        val attempts = db.query("DELETE FROM study_attempt WHERE analysis_id = ? RETURNING quiz_id, result_id",
            { rs, _ -> rs.getLong(1) to (rs.getObject(2) as Number?)?.toLong() }, analysisId)
        attempts.mapNotNull { it.second }.forEach { db.update("DELETE FROM quiz_result WHERE id = ?", it) }
        attempts.map { it.first }.forEach { db.update("DELETE FROM quiz WHERE id = ?", it) }
        db.update("DELETE FROM study_draft WHERE analysis_id = ?", analysisId)
        db.update("DELETE FROM notification WHERE source_key = ?", "analysis-$analysisId")
        val noteId = db.query("SELECT note_id FROM study_ai_analysis WHERE id = ?",
            { rs, _ -> (rs.getObject(1) as Number?)?.toLong() }, analysisId).firstOrNull()
        db.update("DELETE FROM study_ai_analysis WHERE id = ?", analysisId)
        if (noteId != null) db.update("DELETE FROM note WHERE id = ?", noteId)
    }

    /** @return IDs de los cursos creados por el usuario. */
    fun courseIdsCreatedBy(userId: Long): List<Long> =
        db.queryForList("SELECT id FROM courses WHERE created_by = ?", Long::class.java, userId).filterNotNull()

    /** @return true si el usuario tiene un análisis en curso (los de más de 5 minutos se consideran vencidos). */
    fun hasActiveAnalysis(userId: Long): Boolean = db.queryForObject(
        "SELECT EXISTS(SELECT 1 FROM study_ai_analysis WHERE owner_id = ? AND status = 'PROCESSING' AND created_at > now() - interval '5 minutes')",
        Boolean::class.java, userId) == true

    /**
     * Elimina lo que quede asociado al usuario y, al final, la cuenta. Los cursos propios se eliminan antes
     * con [deleteCourse]. @param userId cuenta a eliminar.
     */
    fun deleteUserData(userId: Long) {
        db.update("DELETE FROM study_attempt WHERE owner_id = ?", userId)
        db.update("DELETE FROM study_draft WHERE owner_id = ?", userId)
        db.update("DELETE FROM quiz_result WHERE user_id = ?", userId)
        db.update("DELETE FROM notification WHERE source_key IN (SELECT 'analysis-' || id FROM study_ai_analysis WHERE owner_id = ?)", userId)
        db.update("DELETE FROM study_ai_analysis WHERE owner_id = ?", userId)
        db.update("DELETE FROM note WHERE user_id = ?", userId)
        db.update("DELETE FROM notification WHERE user_id = ?", userId)
        db.update("DELETE FROM course_progress WHERE user_id = ?", userId)
        db.update("DELETE FROM course_user WHERE user_id = ?", userId)
        db.update("DELETE FROM account_challenge WHERE user_id = ?", userId)
        db.update("DELETE FROM study_ai_budget WHERE owner_id = ?", userId)
        db.update("DELETE FROM user_role WHERE user_id = ?", userId)
        db.update("DELETE FROM users WHERE id = ?", userId)
    }
}
