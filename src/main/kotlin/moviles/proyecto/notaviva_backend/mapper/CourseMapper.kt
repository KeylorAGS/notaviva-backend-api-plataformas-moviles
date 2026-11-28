package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.dto.CourseProgressResponseDto
import moviles.proyecto.notaviva_backend.dto.CourseResponseDto
import moviles.proyecto.notaviva_backend.entity.Course
import moviles.proyecto.notaviva_backend.entity.CourseProgress
import org.springframework.stereotype.Component

/** Traduce Course / CourseProgress (entidades) -> DTOs de respuesta. */
@Component
class CourseMapper {

    fun toCourseResponse(course: Course): CourseResponseDto = CourseResponseDto(
        id = course.id,
        name = course.name,
        // User completo -> solo su id
        createdBy = requireNotNull(course.createdBy) { "Course ${course.id} no tiene creador" }.id,
        syllabusUrl = course.syllabusUrl,
        syllabusStatus = course.syllabusStatus
    )

    fun toProgressResponse(progress: CourseProgress): CourseProgressResponseDto = CourseProgressResponseDto(
        // La clave compuesta (CourseProgressId) se aplana
        courseId = progress.id.courseId,
        userId = progress.id.userId,
        coveragePercent = progress.coveragePercent,
        updatedAt = progress.updatedAt
    )
}
