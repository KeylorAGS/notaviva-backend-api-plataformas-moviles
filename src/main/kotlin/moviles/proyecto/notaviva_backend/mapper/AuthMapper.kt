package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.dto.AuthResponseDto
import moviles.proyecto.notaviva_backend.entity.User
import org.springframework.stereotype.Component

/** Traduce la entidad a la respuesta pública; excluye contraseña y datos internos. */
@Component
class AuthMapper {
    /** @param user Usuario autenticado. @return Datos públicos y nombres de roles. */
    fun toResponse(user: User): AuthResponseDto = AuthResponseDto(
        id = user.id, email = user.email, firstName = user.firstName, lastName = user.lastName,
        avatarUrl = user.avatarUrl, roles = user.roles.map { it.name }.sorted()
    )
}
