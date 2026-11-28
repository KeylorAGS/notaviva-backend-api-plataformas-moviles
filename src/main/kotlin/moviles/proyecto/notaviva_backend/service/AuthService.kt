package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.entity.User
import moviles.proyecto.notaviva_backend.exception.AuthException
import moviles.proyecto.notaviva_backend.exception.EmailAlreadyExistsException
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.repository.RoleRepository
import moviles.proyecto.notaviva_backend.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale

/** Autentica y registra con BCrypt; no conoce DTOs ni emite JWT todavía. */
@Service
class AuthService(
    private val userRepository: UserRepository,
    private val roleRepository: RoleRepository,
    private val passwordEncoder: PasswordEncoder
) {
    /** Comprueba el hash y rechaza cuentas suspendidas sin revelar la causa. @return Usuario válido. */
    @Transactional(readOnly = true)
    fun login(email: String, password: String): User {
        if (password.isBlank() || password.toByteArray(Charsets.UTF_8).size > 72) invalidCredentials()
        val user = userRepository.findByEmail(normalizeEmail(email)).orElseThrow {
            AuthException("Correo o contraseña incorrectos")
        }
        if (!user.enabled || user.tokenExpired || !passwordEncoder.matches(password, user.password)) invalidCredentials()
        // Materializa roles antes de salir de la transacción.
        user.roles.size
        return user
    }

    /** Crea un estudiante con contraseña protegida con hash. @return Nueva entidad sin privilegios de admin. */
    @Transactional
    fun register(firstName: String, lastName: String, email: String, password: String): User {
        val normalized = normalizeEmail(email)
        if (firstName.isBlank() || lastName.isBlank() || firstName.trim().length > 100 || lastName.trim().length > 100) {
            throw InputException("Nombre y apellido son obligatorios y admiten hasta 100 caracteres")
        }
        if (normalized.isBlank() || normalized.length > 254 || !normalized.contains('@')) {
            throw InputException("Correo inválido")
        }
        if (password.length < 8 || password.toByteArray(Charsets.UTF_8).size > 72) {
            throw InputException("La contraseña debe tener al menos 8 caracteres y como máximo 72 bytes UTF-8")
        }
        if (userRepository.findByEmail(normalized).isPresent) {
            throw EmailAlreadyExistsException("Ya existe una cuenta con ese correo")
        }
        val studentRole = roleRepository.findByName("STUDENT").orElseThrow {
            IllegalStateException("Falta el rol STUDENT; revise NV-03")
        }
        return userRepository.saveAndFlush(User(email = normalized, password = checkNotNull(passwordEncoder.encode(password)) { "No se pudo generar el hash de la contraseña" },
            firstName = firstName.trim(), lastName = lastName.trim(), roles = mutableSetOf(studentRole)))
    }

    /** Normaliza correos nuevos; no modifica cuentas históricas de forma automática. */
    private fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

    /** Rechaza credenciales sin revelar si la cuenta existe o está suspendida. */
    private fun invalidCredentials(): Nothing = throw AuthException("Correo o contraseña incorrectos")
}
