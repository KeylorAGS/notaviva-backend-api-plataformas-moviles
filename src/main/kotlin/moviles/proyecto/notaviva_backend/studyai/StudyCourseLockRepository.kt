package moviles.proyecto.notaviva_backend.studyai

import jakarta.persistence.LockModeType
import moviles.proyecto.notaviva_backend.entity.Course
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param

/** Un mismo candado serializa cambios de temario y captura del snapshot. */
interface StudyCourseLockRepository : Repository<Course, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Course c where c.id = :id")
    fun lock(@Param("id") id: Long): Course?

    @Query("select new moviles.proyecto.notaviva_backend.studyai.TopicSnapshot(t.id, t.name) from Topic t where t.course.id = :id order by t.id")
    fun snapshot(@Param("id") id: Long): List<TopicSnapshot>
}
