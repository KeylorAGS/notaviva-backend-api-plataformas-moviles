package moviles.proyecto.notaviva_backend.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.ManyToOne
import jakarta.persistence.MapsId
import jakarta.persistence.Table
import java.io.Serializable
import java.time.LocalDateTime

// ==========================================================================
// [Entidades] User, Role, Privilege
// User<->Role y Role<->Privilege se resuelven con @ManyToMany + @JoinTable
// directo (sin entidades puente propias, a diferencia del diseño anterior).
// ==========================================================================

@Entity
@Table(name = "users")
class User(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false, unique = true)
    var email: String = "",

    @Column(nullable = false)
    var password: String = "",

    @Column(name = "first_name", nullable = false)
    var firstName: String = "",

    @Column(name = "last_name", nullable = false)
    var lastName: String = "",

    @Column(name = "avatar_url")
    var avatarUrl: String? = null,

    @Column(nullable = false)
    var enabled: Boolean = true,

    @Column(name = "token_expired", nullable = false)
    var tokenExpired: Boolean = false,

    @Column(name = "credentials_version", nullable = false)
    var credentialsVersion: Long = 0,

    @Column(name = "email_verified", nullable = false)
    var emailVerified: Boolean = false,

    @Column(name = "create_date", nullable = false)
    var createDate: LocalDateTime = LocalDateTime.now(),

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "user_role",
        joinColumns = [JoinColumn(name = "user_id")],
        inverseJoinColumns = [JoinColumn(name = "role_id")]
    )
    var roles: MutableSet<Role> = mutableSetOf()
)

@Entity
@Table(name = "roles")
class Role(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false, unique = true)
    var name: String = "",

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "role_privilege",
        joinColumns = [JoinColumn(name = "role_id")],
        inverseJoinColumns = [JoinColumn(name = "privilege_id")]
    )
    var privileges: MutableSet<Privilege> = mutableSetOf()
)

@Entity
@Table(name = "privileges")
class Privilege(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false, unique = true)
    var name: String = ""
)

// ==========================================================================
// [Entidades] Course, CourseProgress
// Course<->User (matricula) se resuelve igual que arriba: @ManyToMany +
// @JoinTable("course_user"). CourseProgress SI es entidad propia porque
// necesita columnas extra (coveragePercent, updatedAt) que un join table
// simple no puede llevar.
// ==========================================================================

@Entity
@Table(name = "courses")
class Course(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false)
    var name: String = "",

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    var createdBy: User? = null,

    @Column(name = "syllabus_url")
    var syllabusUrl: String? = null,

    @Column(name = "syllabus_status", nullable = false)
    var syllabusStatus: String = "pending",

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "course_user",
        joinColumns = [JoinColumn(name = "course_id")],
        inverseJoinColumns = [JoinColumn(name = "user_id")]
    )
    var enrolledUsers: MutableSet<User> = mutableSetOf()
)

/** Clave compuesta de CourseProgress: (courseId, userId). */
@Embeddable
data class CourseProgressId(
    @Column(name = "course_id")
    var courseId: Long = 0,

    @Column(name = "user_id")
    var userId: Long = 0
) : Serializable

/**
 * Progreso de un usuario en un curso. Entidad propia (no join table) por
 * las 2 columnas extra que pide el issue: coveragePercent y updatedAt.
 * @MapsId hace que Hibernate derive courseId/userId de las relaciones
 * course/user en vez de tener que setearlos a mano por separado.
 */
@Entity
@Table(name = "course_progress")
class CourseProgress(
    @EmbeddedId
    var id: CourseProgressId = CourseProgressId(),

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("courseId")
    @JoinColumn(name = "course_id")
    var course: Course? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    var user: User? = null,

    @Column(name = "coverage_percent", nullable = false)
    var coveragePercent: Int = 0,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now()
)
