package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.dto.AdminUserResponseDto
import moviles.proyecto.notaviva_backend.entity.User
import org.springframework.stereotype.Component

/** Filtra la información pública requerida por 44 Gestión usuarios. */
@Component
class AdminUserMapper {
    /** @return Estado y perfil administrativo sin password. */
    fun toResponse(user: User): AdminUserResponseDto = AdminUserResponseDto(user.id, user.email,
        user.firstName, user.lastName, user.enabled, user.roles.map { it.name }.sorted())
}
