package moviles.proyecto.notaviva_backend.dto

import java.time.LocalDateTime
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** Respuesta de un curso. createdBy es solo el id del creador (no el User completo). */
data class CourseResponseDto(
    val id: Long,
    val name: String,
    val createdBy: Long,
    val syllabusUrl: String?,
    val syllabusStatus: String
)

/** Respuesta del progreso de un usuario en un curso (la clave compuesta se aplana a courseId + userId). */
data class CourseProgressResponseDto(
    val courseId: Long,
    val userId: Long,
    val coveragePercent: Int,
    val updatedAt: LocalDateTime
)

/** Datos para crear un curso; el servidor decide creador y matrícula. */
data class CourseCreateDto(
    /** Nombre visible del curso. */
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 120, message = "El nombre admite hasta 120 caracteres")
    val name: String
)

/** Datos para renombrar un curso propio. */
data class CourseUpdateDto(
    /** Nombre nuevo del curso. */
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 120, message = "El nombre admite hasta 120 caracteres")
    val name: String
)
