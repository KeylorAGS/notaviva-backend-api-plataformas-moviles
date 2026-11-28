package moviles.proyecto.notaviva_backend.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** Confirmación para eliminar la propia cuenta: se vuelve a pedir la contraseña. */
data class DeleteAccountRequestDto(
    /** Contraseña actual de la cuenta. */
    @field:NotBlank(message = "Escribí tu contraseña para confirmar")
    @field:Size(max = 72, message = "Contraseña inválida")
    val password: String = ""
)
