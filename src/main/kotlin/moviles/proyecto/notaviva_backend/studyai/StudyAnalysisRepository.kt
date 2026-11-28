package moviles.proyecto.notaviva_backend.studyai

import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

/** Consulta análisis privados e historial necesario para el progreso acumulado. */
interface StudyAnalysisRepository : JpaRepository<StudyAnalysis, Long> {
    fun findByCourseIdAndStatus(courseId: Long, status: AnalysisStatus): List<StudyAnalysis>
    fun existsByCourseIdAndStatus(courseId: Long, status: AnalysisStatus): Boolean
    /** @return Análisis del usuario en un estado (estadísticas personales). */
    fun countByOwnerIdAndStatus(ownerId: Long, status: AnalysisStatus): Long
    /** @return Análisis globales en un estado (métricas del panel admin). */
    fun countByStatus(status: AnalysisStatus): Long

    /** @return Página de análisis del usuario en un curso. */
    fun findByOwnerIdAndCourseIdOrderByIdDesc(
        ownerId: Long, courseId: Long, pageable: Pageable
    ): List<StudyAnalysis>

    /** @return Análisis terminados del mismo usuario y curso. */
    fun findByOwnerIdAndCourseIdAndStatus(
        ownerId: Long, courseId: Long, status: AnalysisStatus
    ): List<StudyAnalysis>
}
