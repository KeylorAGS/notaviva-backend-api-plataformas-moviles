package moviles.proyecto.notaviva_backend.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** Credenciales recibidas por login; no admite roles ni identificadores del cliente. */
data class LoginRequestDto(
    /** Correo obligatorio con formato válido. */
    @field:NotBlank(message = "El correo es obligatorio")
    @field:Email(message = "El correo no tiene un formato válido")
    @field:Size(max = 254, message = "El correo admite hasta 254 caracteres")
    val email: String,
    /** Contraseña; el servicio también comprueba el máximo de 72 bytes UTF-8. */
    @field:NotBlank(message = "La contraseña es obligatoria")
    @field:Size(max = 72, message = "La contraseña admite hasta 72 caracteres")
    val password: String
)

/** Datos de registro; la asignación del rol STUDENT pertenece al servidor. */
data class RegisterRequestDto(
    /** Nombre del estudiante. */
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 100, message = "El nombre admite hasta 100 caracteres")
    val firstName: String,
    /** Apellido del estudiante. */
    @field:NotBlank(message = "El apellido es obligatorio")
    @field:Size(max = 100, message = "El apellido admite hasta 100 caracteres")
    val lastName: String,
    /** Correo usado para iniciar sesión. */
    @field:NotBlank(message = "El correo es obligatorio")
    @field:Email(message = "El correo no tiene un formato válido")
    @field:Size(max = 254, message = "El correo admite hasta 254 caracteres")
    val email: String,
    /** Contraseña inicial; BCrypt limita además su longitud en bytes. */
    @field:NotBlank(message = "La contraseña es obligatoria")
    @field:Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    val password: String
)

/** Respuesta pública de autenticación; NV-05 completará el contrato con JWT. */
data class AuthResponseDto(
    /** Identificador del usuario. */
    val id: Long,
    /** Correo normalizado. */
    val email: String,
    /** Nombre visible. */
    val firstName: String,
    /** Apellido visible. */
    val lastName: String,
    /** Referencia de avatar opcional. */
    val avatarUrl: String?,
    /** Nombres de roles asignados por el servidor. */
    val roles: List<String>
)
