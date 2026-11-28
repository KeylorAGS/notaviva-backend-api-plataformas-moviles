package moviles.proyecto.notaviva_backend.service

import moviles.proyecto.notaviva_backend.config.SeedProperties
import moviles.proyecto.notaviva_backend.entity.*
import moviles.proyecto.notaviva_backend.repository.*
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale

/** Carga roles y datos opcionales sin borrar filas ni restablecer contraseñas existentes. */
@Service
class SeedService(
    private val users: UserRepository,
    private val roles: RoleRepository,
    private val privileges: PrivilegeRepository,
    private val courses: CourseRepository,
    private val progress: CourseProgressRepository,
    private val topics: TopicRepository,
    private val encoder: PasswordEncoder,
    private val properties: SeedProperties
) {
    /** Crea faltantes en una transacción; una segunda ejecución conserva IDs y contraseñas. */
    @Transactional
    fun initialize() {
        val read = ensurePrivilege("READ_COURSE")
        val manage = ensurePrivilege("MANAGE_COURSE")
        val student = ensureRole("STUDENT", setOf(read))
        val admin = ensureRole("ADMIN", setOf(read, manage))
        if (properties.adminEnabled) {
            ensureUser(properties.adminEmail, properties.adminPassword, "Admin", "NotaViva", admin)
        }
        if (properties.demoEnabled) {
            val demo = ensureUser(properties.demoEmail, properties.demoPassword, "María", "Fernández", student)
            val course = courses.findByCreatedById(demo.id).firstOrNull { it.name == "NotaViva Demo" }
                ?: courses.saveAndFlush(Course(name = "NotaViva Demo", createdBy = demo,
                    enrolledUsers = mutableSetOf(demo)))
            if (topics.findByCourseIdOrderByIdAsc(course.id).isEmpty()) {
                topics.save(Topic(course = course, name = "Introducción a JWT"))
            }
            if (progress.findByCourseIdAndUserId(course.id, demo.id).isEmpty) {
                progress.save(CourseProgress(id = CourseProgressId(course.id, demo.id), course = course,
                    user = demo, coveragePercent = 0))
            }
        }
    }

    /** @return Privilegio existente o recién creado. */
    private fun ensurePrivilege(name: String): Privilege =
        privileges.findAll().firstOrNull { it.name == name } ?: privileges.save(Privilege(name = name))

    /** @return Rol con sus privilegios mínimos, sin eliminar privilegios adicionales. */
    private fun ensureRole(name: String, required: Set<Privilege>): Role {
        val role = roles.findByName(name).orElseGet { roles.save(Role(name = name)) }
        required.forEach { privilege ->
            if (role.privileges.none { it.name == privilege.name }) role.privileges.add(privilege)
        }
        return roles.save(role)
    }

    /** @return Usuario existente sin modificarlo; valida y cifra únicamente cuentas nuevas. */
    private fun ensureUser(email: String, password: String, first: String, last: String, role: Role): User {
        val normalized = email.trim().lowercase(Locale.ROOT)
        require(normalized.isNotBlank() && normalized.contains('@')) { "Defina un correo de seed válido" }
        val existing = users.findByEmail(normalized)
        if (existing.isPresent) return existing.get()
        require(password.length >= 8 && password.toByteArray(Charsets.UTF_8).size <= 72) {
            "La contraseña de seed debe tener al menos 8 caracteres y como máximo 72 bytes UTF-8"
        }
        return users.saveAndFlush(User(email = normalized, password = checkNotNull(encoder.encode(password)) { "No se pudo generar el hash de la contraseña" },
            firstName = first, lastName = last, roles = mutableSetOf(role)))
    }
}
