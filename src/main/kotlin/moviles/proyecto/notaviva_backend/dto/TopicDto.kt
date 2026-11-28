package moviles.proyecto.notaviva_backend.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** Entrada de un tema revisado manualmente. */
data class TopicRequestDto(
    /** Nombre del tema. */
    @field:NotBlank(message = "El tema es obligatorio")
    @field:Size(max = 120, message = "El tema admite hasta 120 caracteres")
    val name: String
)

/** Respuesta pública de un tema, sin relaciones JPA ni material generado. */
data class TopicResponseDto(
    /** Identificador del tema. */
    val id: Long,
    /** Identificador del curso. */
    val courseId: Long,
    /** Nombre del tema. */
    val name: String
)
