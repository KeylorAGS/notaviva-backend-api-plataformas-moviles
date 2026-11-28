package moviles.proyecto.notaviva_backend.dto

import jakarta.validation.constraints.NotNull

/** Fila de gestión de usuarios; no incluye hashes ni tokens. */
data class AdminUserResponseDto(
    /** ID del usuario. */
    val id: Long,
    /** Correo de la cuenta. */
    val email: String,
    /** Nombre visible. */
    val firstName: String,
    /** Apellido visible. */
    val lastName: String,
    /** Indica si puede autenticarse. */
    val enabled: Boolean,
    /** Roles actuales del servidor. */
    val roles: List<String>
)

/** Cambio de estado; no permite modificar roles desde este endpoint. */
data class UserEnabledRequestDto(
    /** Estado nuevo de la cuenta. */
    @field:NotNull(message = "El estado enabled es obligatorio")
    val enabled: Boolean?
)
