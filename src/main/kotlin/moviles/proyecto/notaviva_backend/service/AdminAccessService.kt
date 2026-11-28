package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.exception.ResourceAccessException
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Segunda barrera de rol ADMIN en la capa de negocio (la primera es SecurityConfiguration). */
@Service
@Transactional(readOnly = true)
class AdminAccessService(private val users: UserRepository) {
    /** Lanza 403 si el actor no existe, está suspendido o no es ADMIN. @param actorId ID del JWT. */
    fun requireAdmin(actorId: Long) {
        val actor = users.findById(actorId).orElseThrow { ResourceAccessException("Acceso administrativo requerido") }
        if (!actor.enabled || actor.roles.none { it.name == "ADMIN" }) throw ResourceAccessException("Acceso administrativo requerido")
    }
}
