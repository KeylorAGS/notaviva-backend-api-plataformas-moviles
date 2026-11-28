package moviles.proyecto.notaviva_backend.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** Solo campos editables. Identidad, roles, correo y contraseña no forman parte de este comando. */
data class UpdateProfileRequestDto(
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 100, message = "El nombre admite hasta 100 caracteres")
    val firstName: String,
    @field:NotBlank(message = "El apellido es obligatorio")
    @field:Size(max = 100, message = "El apellido admite hasta 100 caracteres")
    val lastName: String
)
