package moviles.proyecto.notaviva_backend.dto

/** Nuevo contrato del login; registro conserva AuthResponseDto sin token automático. */
data class SessionResponseDto(
    /** JWT firmado para Authorization: Bearer. */
    val accessToken: String,
    /** Esquema de autorización. */
    val tokenType: String,
    /** Segundos de vigencia. */
    val expiresIn: Long,
    /** Perfil público; nunca contraseña. */
    val user: AuthResponseDto
)
