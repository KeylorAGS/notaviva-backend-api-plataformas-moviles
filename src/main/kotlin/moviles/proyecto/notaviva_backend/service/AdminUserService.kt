package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.exception.*
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Administración mínima de cuentas; verifica ADMIN también en la capa de negocio. */
@Service
@Transactional(readOnly = true)
class AdminUserService(private val users: UserRepository) {
    /** @return Página de cuentas sin permitir listas ilimitadas. */
    fun list(actorId: Long, page: Int, size: Int): List<User> {
        requireAdmin(actorId)
        if (page < 0 || size !in 1..100) throw InputException("Página inválida o tamaño fuera de 1..100")
        return users.findAll(PageRequest.of(page, size, Sort.by("id"))).content.onEach { it.roles.size }
    }

    /** @return Cuenta actualizada; evita deshabilitar accidentalmente la sesión propia. */
    @Transactional
    fun setEnabled(actorId: Long, targetId: Long, enabled: Boolean): User {
        requireAdmin(actorId)
        if (actorId == targetId && !enabled) throw InputException("No puede suspender su propia cuenta")
        val user = users.findById(targetId).orElseThrow { MissingResourceException("Usuario no encontrado") }
        user.enabled = enabled
        user.roles.size
        return users.save(user)
    }

    /** Defensa adicional para llamadas que no pasan por el filtro HTTP. */
    private fun requireAdmin(actorId: Long) {
        val actor = users.findById(actorId).orElseThrow { ResourceAccessException("Acceso administrativo requerido") }
        if (!actor.enabled || actor.roles.none { it.name == "ADMIN" }) throw ResourceAccessException("Acceso administrativo requerido")
    }
}
