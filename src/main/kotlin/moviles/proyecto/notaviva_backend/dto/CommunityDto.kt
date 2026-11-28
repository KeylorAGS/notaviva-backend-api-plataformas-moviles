package moviles.proyecto.notaviva_backend.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** Aviso de la bandeja; los nombres de campo coinciden con InboxItem de Android. */
data class NotificationResponseDto(
    /** ID del aviso (path param de PATCH /notifications/{id}/read). */
    val id: Long,
    /** Texto del aviso. */
    val message: String,
    /** true si ya fue leído. */
    val read: Boolean,
    /** Fecha ISO-8601 local. */
    val date: String
)

/** Página de avisos más el total sin leer (contador de la campana). */
data class NotificationPageResponseDto(
    /** Avisos de la página pedida. */
    val rows: List<NotificationResponseDto>,
    /** Total de avisos sin leer del usuario. */
    val unread: Long
)

/** Confirmación de lectura. */
data class NotificationReadResponseDto(
    /** Siempre true tras marcar. */
    val read: Boolean
)

/** Estadísticas personales (tarjetas de Perfil/Progreso). */
data class UserStatisticsResponseDto(
    /** Cursos visibles: creados o matriculados (igual que "Mis cursos"). */
    val courses: Long,
    /** Análisis completados. */
    val analyses: Long,
    /** Prácticas completadas. */
    val attempts: Long,
    /** Promedio de prácticas, 0..100. */
    val averageScore: Long
)

/** Métricas globales del panel admin (mockup 43). */
data class AdminMetricsResponseDto(
    /** Cuentas registradas. */
    val users: Long,
    /** Cuentas habilitadas. */
    val activeUsers: Long,
    /** Cursos creados. */
    val courses: Long,
    /** Análisis completados (apuntes procesados). */
    val completedAnalyses: Long,
    /** Análisis fallidos (salud de la integración de IA). */
    val failedAnalyses: Long,
    /** Prácticas completadas. */
    val quizAttempts: Long,
    /** Llamadas a la IA reservadas hoy por todos los usuarios. */
    val aiCallsToday: Long,
    /** Temarios pendientes de moderación. */
    val pendingSyllabi: Long
)

/** Texto extraído del temario para que el dueño lo revise antes de importarlo. */
data class SyllabusPreviewResponseDto(
    /** Texto plano extraído del PDF o TXT. */
    val text: String
)

/** Temas confirmados por el dueño del curso. */
data class SyllabusTopicsRequestDto(
    /** Nombres de temas únicos, de 1 a 120 caracteres. */
    @field:NotEmpty(message = "Enviá al menos un tema")
    @field:Size(max = 100, message = "Se admiten hasta 100 temas")
    val names: List<String> = emptyList()
)

/** Resultado de la importación. */
data class SyllabusImportResponseDto(
    /** Temas creados. */
    val created: Int
)

/** Decisión de moderación del temario. */
data class SyllabusStatusRequestDto(
    /** pending | approved | rejected. */
    @field:NotBlank(message = "El estado es obligatorio")
    @field:Pattern(regexp = "pending|approved|rejected", message = "Estado inválido: use pending, approved o rejected")
    val status: String = ""
)

/** Fila del listado de moderación de cursos (admin). */
data class AdminCourseResponseDto(
    /** ID del curso. */
    val id: Long,
    /** Nombre del curso. */
    val name: String,
    /** Correo del creador. */
    val ownerEmail: String,
    /** Estado actual del temario. */
    val syllabusStatus: String,
    /** Cantidad de temas cargados. */
    val topicCount: Long
)
