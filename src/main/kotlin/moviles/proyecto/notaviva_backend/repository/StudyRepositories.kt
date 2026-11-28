package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.*
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Optional

/** Acceso a temas persistidos. */
@Repository
interface TopicRepository : JpaRepository<Topic, Long> {
    /** @return Temas del curso ordenados por identificador. */
    fun findByCourseIdOrderByIdAsc(courseId: Long): List<Topic>
    /** @return Tema únicamente si pertenece al curso indicado. */
    fun findByIdAndCourseId(id: Long, courseId: Long): Optional<Topic>
    /** @return Cantidad de temas del curso (panel de moderación y captura). */
    fun countByCourseId(courseId: Long): Long
}

/** Acceso a apuntes; filtrar por usuario no sustituye la autorización del servicio. */
@Repository
interface NoteRepository : JpaRepository<Note, Long> {
    /** @return Historial del usuario, empezando por el apunte más reciente. */
    fun findByUserIdOrderByDateDesc(userId: Long): List<Note>
    /** @return Apuntes del usuario dentro del curso indicado. */
    fun findByCourseIdAndUserIdOrderByDateDesc(courseId: Long, userId: Long): List<Note>
    /** @return Apunte si pertenece al usuario autenticado. */
    fun findByIdAndUserId(id: Long, userId: Long): Optional<Note>
}

/** Acceso a quizzes generados. */
@Repository
interface QuizRepository : JpaRepository<Quiz, Long> {
    /** @return Quizzes del tema, empezando por el más reciente. */
    fun findByTopicIdOrderByGeneratedAtDesc(topicId: Long): List<Quiz>
}

/** Acceso a resultados; cada fila representa un intento. */
@Repository
interface QuizResultRepository : JpaRepository<QuizResult, Long> {
    /** @return Intentos del usuario ordenados por fecha. */
    fun findByUserIdOrderByDateDesc(userId: Long): List<QuizResult>
    /** @return Intentos del usuario para un quiz. */
    fun findByQuizIdAndUserIdOrderByDateDesc(quizId: Long, userId: Long): List<QuizResult>
    /** @return Intentos completados por el usuario. */
    fun countByUserId(userId: Long): Long
    /** @return Promedio de puntaje del usuario; null si aún no tiene intentos. */
    @Query("select avg(r.score) from QuizResult r where r.user.id = :userId")
    fun averageScore(@Param("userId") userId: Long): Double?
}

/** Acceso a la bandeja de notificaciones internas. */
@Repository
interface NotificationRepository : JpaRepository<Notification, Long> {
    /** @return Avisos del usuario ordenados por fecha. */
    fun findByUserIdOrderByDateDesc(userId: Long): List<Notification>
    /** @return Aviso si pertenece al usuario. */
    fun findByIdAndUserId(id: Long, userId: Long): Optional<Notification>
    /** @return Cantidad de avisos que el usuario aún no ha leído. */
    fun countByUserIdAndIsReadFalse(userId: Long): Long
    /** @return Página de avisos del usuario, más recientes primero. */
    fun findByUserIdOrderByDateDescIdDesc(userId: Long, pageable: Pageable): List<Notification>
    /** @return Página de avisos no leídos (query param unread=true). */
    fun findByUserIdAndIsReadFalseOrderByDateDescIdDesc(userId: Long, pageable: Pageable): List<Notification>

    /**
     * Inserta un aviso una sola vez por evento: source_key es único (migración NV21), así que repetir
     * la operación (reintento, doble confirmación) no duplica el aviso. @return 1 si se insertó, 0 si ya existía.
     */
    @Modifying
    @Query(value = """INSERT INTO notification(user_id, is_read, message, date, source_key)
        VALUES (:userId, false, :message, now(), :sourceKey) ON CONFLICT (source_key) DO NOTHING""", nativeQuery = true)
    fun insertOnce(@Param("userId") userId: Long, @Param("message") message: String, @Param("sourceKey") sourceKey: String): Int
}
