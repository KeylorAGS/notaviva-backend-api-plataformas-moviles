package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.Note
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param

interface StudyGuardRepository : Repository<Note, Long> {
    fun existsByCourseId(courseId: Long): Boolean

    /** Conserva la protección de apuntes anteriores; ignora solo borradores FAILED vacíos. */
    @Query("""
        select case when count(n) > 0 then true else false end from Note n
        where n.course.id = :courseId and not exists (
            select a.id from StudyAnalysis a where a.note = n
            and a.status = moviles.proyecto.notaviva_backend.studyai.AnalysisStatus.FAILED
            and n.content = ''
        )
    """)
    fun hasContentOutsideFailedAnalysis(@Param("courseId") courseId: Long): Boolean
}
