package moviles.proyecto.notaviva_backend.repository

import moviles.proyecto.notaviva_backend.entity.Course
import moviles.proyecto.notaviva_backend.entity.CourseProgress
import moviles.proyecto.notaviva_backend.entity.CourseProgressId
import moviles.proyecto.notaviva_backend.entity.Privilege
import moviles.proyecto.notaviva_backend.entity.Role
import moviles.proyecto.notaviva_backend.entity.User
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Optional

// ==========================================================================
// [Repositorios] UserRepository, RoleRepository
// ==========================================================================

@Repository
interface UserRepository : JpaRepository<User, Long> {
    /** Usado para login: busca un usuario por su correo institucional. */
    fun findByEmail(@Param("email") email: String): Optional<User>

    /** @return Cantidad de cuentas habilitadas (métrica del panel admin). */
    fun countByEnabledTrue(): Long

    /**
     * Búsqueda del panel admin por correo o nombre. El patrón llega con % y _ escapados con '!',
     * así que se tratan como texto literal, no como comodines.
     */
    @Query("select u from User u where lower(concat(u.email, ' ', u.firstName, ' ', u.lastName)) like :pattern escape '!' order by u.id")
    fun search(@Param("pattern") pattern: String, pageable: Pageable): List<User>
}

@Repository
interface RoleRepository : JpaRepository<Role, Long> {
    /** Usado al registrar un usuario nuevo, para asignarle el rol STUDENT por defecto. */
    fun findByName(@Param("name") name: String): Optional<Role>
}

@Repository
interface PrivilegeRepository : JpaRepository<Privilege, Long>

// ==========================================================================
// [Repositorios] CourseRepository, CourseProgressRepository
// ==========================================================================

@Repository
interface CourseRepository : JpaRepository<Course, Long> {
    /** @return Cursos creados por el usuario o en los que está matriculado, sin duplicados. */
    @Query("select distinct c from Course c left join c.enrolledUsers u where c.createdBy.id = :userId or u.id = :userId order by c.id")
    fun findVisibleTo(@Param("userId") userId: Long): List<Course>

    /** Cursos creados por un usuario (para el admin, o "mis cursos creados"). */
    fun findByCreatedById(@Param("userId") userId: Long): List<Course>

    /** Cursos en los que un usuario está matriculado — para la pantalla "Mis cursos". */
    fun findByEnrolledUsersId(@Param("userId") userId: Long): List<Course>

    /** Moderación: cursos con un estado de temario (query param syllabusStatus). */
    fun findBySyllabusStatusOrderByIdAsc(@Param("status") status: String, pageable: Pageable): List<Course>

    /** Moderación: todos los cursos, paginados. */
    fun findAllByOrderByIdAsc(pageable: Pageable): List<Course>

    /** @return Cantidad de temarios en un estado (p. ej. pendientes de moderar). */
    fun countBySyllabusStatus(@Param("status") status: String): Long
}

@Repository
interface CourseProgressRepository : JpaRepository<CourseProgress, CourseProgressId> {
    /** El progreso de un usuario en un curso específico — para el Reporte de brechas. */
    fun findByCourseIdAndUserId(
        @Param("courseId") courseId: Long,
        @Param("userId") userId: Long
    ): Optional<CourseProgress>

    /** Todo el progreso de un usuario, en todos sus cursos — para la pantalla Home. */
    fun findByUserId(@Param("userId") userId: Long): List<CourseProgress>
}