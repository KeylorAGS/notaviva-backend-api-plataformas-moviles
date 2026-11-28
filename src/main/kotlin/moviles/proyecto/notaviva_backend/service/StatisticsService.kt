package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.repository.AiUsageRepository
import moviles.proyecto.notaviva_backend.repository.CourseRepository
import moviles.proyecto.notaviva_backend.repository.QuizResultRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import moviles.proyecto.notaviva_backend.studyai.AnalysisStatus
import moviles.proyecto.notaviva_backend.studyai.StudyAnalysisRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import kotlin.math.roundToLong

/** Estadísticas personales calculadas por el servicio. */
data class UserStatistics(val courses: Long, val analyses: Long, val attempts: Long, val averageScore: Long)

/** Métricas globales del panel admin. */
data class AdminMetrics(val users: Long, val activeUsers: Long, val courses: Long, val completedAnalyses: Long,
    val failedAnalyses: Long, val quizAttempts: Long, val aiCallsToday: Long, val pendingSyllabi: Long)

/** Agrega conteos con repositorios; ningún SQL vive en los Controllers. */
@Service
@Transactional(readOnly = true)
class StatisticsService(
    private val users: UserRepository,
    private val courses: CourseRepository,
    private val analyses: StudyAnalysisRepository,
    private val results: QuizResultRepository,
    private val aiUsage: AiUsageRepository,
    private val admin: AdminAccessService
) {
    /** "Cursos" usa la misma regla que Mis cursos (creados + matriculados), así los números coinciden. */
    fun forUser(actorId: Long) = UserStatistics(
        courses = courses.findVisibleTo(actorId).size.toLong(),
        analyses = analyses.countByOwnerIdAndStatus(actorId, AnalysisStatus.COMPLETED),
        attempts = results.countByUserId(actorId),
        averageScore = (results.averageScore(actorId) ?: 0.0).roundToLong()
    )

    /** @return métricas globales; 403 si el actor no es ADMIN. */
    fun forAdmin(actorId: Long): AdminMetrics {
        admin.requireAdmin(actorId)
        return AdminMetrics(
            users = users.count(), activeUsers = users.countByEnabledTrue(), courses = courses.count(),
            completedAnalyses = analyses.countByStatus(AnalysisStatus.COMPLETED),
            failedAnalyses = analyses.countByStatus(AnalysisStatus.FAILED),
            quizAttempts = results.count(), aiCallsToday = aiUsage.callsToday(),
            pendingSyllabi = courses.countBySyllabusStatus("pending")
        )
    }
}
