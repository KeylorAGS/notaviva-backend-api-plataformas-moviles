package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.Notification
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.repository.NotificationRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Resultado de servicio: página de avisos + total sin leer. */
data class NotificationPage(val rows: List<Notification>, val unread: Long)

/** Bandeja interna de avisos. La lectura NO escribe: los avisos se crean cuando ocurre el evento. */
@Service
@Transactional(readOnly = true)
class NotificationService(private val notifications: NotificationRepository) {
    /** @param page página desde 0. @param unreadOnly filtra no leídos. @return página del propio usuario. */
    fun page(actorId: Long, page: Int, unreadOnly: Boolean): NotificationPage {
        if (page !in 0..10000) throw InputException("Página inválida")
        val request = PageRequest.of(page, PAGE_SIZE)
        val rows = if (unreadOnly) notifications.findByUserIdAndIsReadFalseOrderByDateDescIdDesc(actorId, request)
            else notifications.findByUserIdOrderByDateDescIdDesc(actorId, request)
        return NotificationPage(rows, notifications.countByUserIdAndIsReadFalse(actorId))
    }

    /** Marca como leído solo si el aviso es del actor; si no, 404 (no revela que exista). */
    @Transactional
    fun markRead(actorId: Long, notificationId: Long) {
        val notification = notifications.findByIdAndUserId(notificationId, actorId)
            .orElseThrow { MissingResourceException("Notificación no encontrada") }
        notification.isRead = true
        notifications.save(notification)
    }

    /** Aviso de análisis terminado; idempotente por source_key. Se llama dentro de la transacción del análisis. */
    @Transactional
    fun analysisCompleted(ownerId: Long, analysisId: Long, title: String, missingTopics: Int) {
        val detail = if (missingTopics == 0) "cubriste todo el temario" else "$missingTopics temas por reforzar"
        notifications.insertOnce(ownerId, "Análisis completado: $title · $detail".take(255), "analysis-$analysisId")
    }

    /** Aviso al dueño cuando el admin modera su temario. La clave incluye el estado para avisar cada cambio. */
    @Transactional
    fun syllabusModerated(ownerId: Long, courseId: Long, courseName: String, status: String) {
        val text = when (status) {
            "approved" -> "Tu temario de $courseName fue aprobado"
            "rejected" -> "Tu temario de $courseName fue rechazado; revisá los temas"
            else -> "Tu temario de $courseName volvió a revisión"
        }
        notifications.insertOnce(ownerId, text.take(255), "syllabus-$courseId-$status-${System.currentTimeMillis()}")
    }

    private companion object { const val PAGE_SIZE = 20 }
}
