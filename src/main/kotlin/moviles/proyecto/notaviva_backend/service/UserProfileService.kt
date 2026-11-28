package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Recupera la identidad persistida para el perfil propio. */
@Service
class UserProfileService(private val users: UserRepository) {
    /** @return Usuario persistido; el Controller proporciona la identidad del contexto. */
    @Transactional(readOnly = true)
    fun findMe(actorId: Long): User {
        val user = users.findById(actorId).orElseThrow { MissingResourceException("Usuario no encontrado") }
        user.roles.size
        return user
    }
    /** Actualiza únicamente el perfil del actor del contexto de seguridad. */
    @Transactional
    fun updateMe(actorId: Long, firstName: String, lastName: String): User {
        val first = firstName.trim()
        val last = lastName.trim()
        if (first.length !in 1..100 || last.length !in 1..100 ||
            first.any { it.isISOControl() } || last.any { it.isISOControl() })
            throw InputException("Nombre y apellido deben tener entre 1 y 100 caracteres sin controles")
        val user = users.findById(actorId).orElseThrow { MissingResourceException("Usuario no encontrado") }
        user.firstName = first
        user.lastName = last
        user.roles.size
        return users.saveAndFlush(user)
    }
}
