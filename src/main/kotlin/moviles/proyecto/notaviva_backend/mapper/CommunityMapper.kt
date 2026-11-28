package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.dto.*
import moviles.proyecto.notaviva_backend.entity.Notification
import moviles.proyecto.notaviva_backend.service.AdminCourseRow
import moviles.proyecto.notaviva_backend.service.AdminMetrics
import moviles.proyecto.notaviva_backend.service.NotificationPage
import moviles.proyecto.notaviva_backend.service.UserStatistics
import org.springframework.stereotype.Component

/** Traduce entidades y resultados de servicio de avisos, estadísticas y administración a DTOs. */
@Component
class CommunityMapper {
    /** @return aviso sin exponer el usuario dueño. */
    fun toResponse(notification: Notification) = NotificationResponseDto(
        id = notification.id, message = notification.message,
        read = notification.isRead, date = notification.date.toString())

    /** @return página + contador de no leídos. */
    fun toResponse(page: NotificationPage) = NotificationPageResponseDto(page.rows.map { toResponse(it) }, page.unread)

    /** @return estadísticas personales. */
    fun toResponse(stats: UserStatistics) =
        UserStatisticsResponseDto(stats.courses, stats.analyses, stats.attempts, stats.averageScore)

    /** @return métricas globales. */
    fun toResponse(m: AdminMetrics) = AdminMetricsResponseDto(m.users, m.activeUsers, m.courses,
        m.completedAnalyses, m.failedAnalyses, m.quizAttempts, m.aiCallsToday, m.pendingSyllabi)

    /** @return fila de moderación sin datos privados del creador. */
    fun toResponse(row: AdminCourseRow) = AdminCourseResponseDto(row.course.id, row.course.name,
        row.course.createdBy?.email.orEmpty(), row.course.syllabusStatus, row.topicCount)
}
