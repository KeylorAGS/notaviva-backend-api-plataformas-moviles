package moviles.proyecto.notaviva_backend.service

import jakarta.persistence.EntityManager
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.exception.MissingResourceException
import moviles.proyecto.notaviva_backend.exception.ResourceConflictException
import moviles.proyecto.notaviva_backend.repository.DataDeletionRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import moviles.proyecto.notaviva_backend.studyai.StudyCourseLockRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Eliminación de la propia cuenta y de todos sus datos (derecho de supresión; requisito de las tiendas de apps). */
@Service
@Transactional(readOnly = true)
class AccountDeletionService(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    private val courseLocks: StudyCourseLockRepository,
    private val deletion: DataDeletionRepository,
    private val entityManager: EntityManager
) {
    /**
     * Borra la cuenta del usuario autenticado, sus cursos y todo lo asociado, en una sola transacción.
     * 400 si la contraseña no coincide, 409 si es una cuenta de administración o si hay un análisis en curso.
     * Los tokens ya emitidos dejan de valer porque la cuenta deja de existir (el conversor la busca en la BD).
     * @param actorId usuario del JWT. @param password contraseña de confirmación.
     */
    @Transactional
    fun delete(actorId: Long, password: String) {
        val user = users.findById(actorId).orElseThrow { MissingResourceException("Cuenta no encontrada") }
        // Una contraseña de más de 72 bytes hace fallar a BCrypt: se trata como incorrecta.
        val matches = runCatching { encoder.matches(password, user.password) }.getOrDefault(false)
        if (!matches) throw InputException("La contraseña no es correcta")
        if (user.roles.any { it.name == "ADMIN" }) {
            throw ResourceConflictException("Las cuentas de administración no se eliminan desde la app")
        }
        if (deletion.hasActiveAnalysis(actorId)) {
            throw ResourceConflictException("Tenés un análisis en curso; esperá a que termine para eliminar tu cuenta")
        }
        deletion.courseIdsCreatedBy(actorId).forEach { courseId ->
            courseLocks.lock(courseId)
            deletion.deleteCourse(courseId)
        }
        deletion.deleteUserData(actorId)
        entityManager.clear()
    }
}
