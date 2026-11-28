package moviles.proyecto.notaviva_backend.entity

import jakarta.persistence.*
import com.fasterxml.jackson.annotation.JsonProperty
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDateTime

/** Tarjeta de estudio almacenada dentro del JSON de un tema. */
data class Flashcard(
    /** Pregunta que se muestra al estudiante. */
    var question: String = "",
    /** Respuesta que se revela al girar la tarjeta. */
    var answer: String = ""
)

/** Página de un apunte; amplía el JSON aprobado para editar cada transcripción. */
data class NoteImage(
    /** Referencia privada del archivo; no almacenar enlaces públicos permanentes. */
    var url: String = "",
    /** Orden de la página, empezando en uno. */
    var order: Int = 1,
    /** Texto editable de esta página; content conserva la unión de las páginas. */
    var transcription: String = ""
)

/** Cobertura de un tema en un apunte; no representa dominio mediante quiz. */
data class TopicCoverage(
    /** Identificador del tema del mismo curso. */
    @get:JsonProperty("topic_id")
    @param:JsonProperty("topic_id")
    var topicId: Long = 0,
    /** Indica si el contenido del apunte cubre el tema. */
    var covered: Boolean = false
)

/** Opción de una pregunta; is_correct nunca debe enviarse antes de responder. */
data class QuizOption(
    /** Texto visible de la opción. */
    var text: String = "",
    /** Clave de corrección reservada para el servidor. */
    @get:JsonProperty("is_correct")
    @param:JsonProperty("is_correct")
    var isCorrect: Boolean = false
)

/** Pregunta persistida dentro de questions_json. */
data class QuizQuestion(
    /** Enunciado que responde el estudiante. */
    var statement: String = "",
    /** Tipo inicial previsto: MULTIPLE_CHOICE. */
    var type: String = "MULTIPLE_CHOICE",
    /** Opciones y clave de corrección. */
    var options: List<QuizOption> = emptyList()
)

/** Tema del temario de un curso con sus flashcards. */
@Entity
@Table(name = "topic")
class Topic(
    /** Identificador generado por PostgreSQL. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,
    /** Curso al que pertenece el tema. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    var course: Course? = null,
    /** Nombre del tema. */
    @Column(nullable = false)
    var name: String = "",
    /** Tarjetas guardadas juntas como JSON. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "flashcards_json", columnDefinition = "json", nullable = false)
    var flashcardsJson: List<Flashcard> = emptyList()
)

/** Apunte de un estudiante, con páginas, texto consolidado y cobertura. */
@Entity
@Table(name = "note")
class Note(
    /** Identificador generado. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,
    /** Curso al que corresponde el apunte. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    var course: Course? = null,
    /** Propietario del apunte. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User? = null,
    /** Fecha de creación. */
    @Column(nullable = false)
    var date: LocalDateTime = LocalDateTime.now(),
    /** Texto consolidado; lo actualizará el futuro servicio al editar páginas. */
    @Column(nullable = false, columnDefinition = "text")
    var content: String = "",
    /** Indica que el estudiante corrigió la transcripción. */
    @Column(name = "manually_edited", nullable = false)
    var manuallyEdited: Boolean = false,
    /** Páginas ordenadas y sus transcripciones. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "images_json", columnDefinition = "json", nullable = false)
    var imagesJson: List<NoteImage> = emptyList(),
    /** Cobertura por tema, independiente de las notas de los quizzes. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gaps_json", columnDefinition = "json", nullable = false)
    var gapsJson: List<TopicCoverage> = emptyList()
)

/** Quiz generado para reforzar un tema. */
@Entity
@Table(name = "quiz")
class Quiz(
    /** Identificador generado. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,
    /** Tema que se refuerza. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    var topic: Topic? = null,
    /** Fecha de generación. */
    @Column(name = "generated_at", nullable = false)
    var generatedAt: LocalDateTime = LocalDateTime.now(),
    /** Preguntas con respuestas correctas; se expondrán mediante DTOs seguros. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "questions_json", columnDefinition = "json", nullable = false)
    var questionsJson: List<QuizQuestion> = emptyList()
)

/** Intento de quiz de un usuario; permite conservar varios intentos. */
@Entity
@Table(name = "quiz_result")
class QuizResult(
    /** Identificador del intento. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,
    /** Quiz respondido. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    var quiz: Quiz? = null,
    /** Usuario que respondió. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User? = null,
    /** Porcentaje de aciertos; el futuro servicio lo calculará en el servidor. */
    @Column(nullable = false)
    var score: Int = 0,
    /** Fecha del intento. */
    @Column(nullable = false)
    var date: LocalDateTime = LocalDateTime.now()
)

/** Aviso interno destinado a un usuario; no implementa push por sí mismo. */
@Entity
@Table(name = "notification")
class Notification(
    /** Identificador del aviso. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,
    /** Destinatario del aviso. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User? = null,
    /** Marca de lectura. */
    @Column(name = "is_read", nullable = false)
    var isRead: Boolean = false,
    /** Mensaje breve del aviso. */
    @Column(nullable = false, length = 255)
    var message: String = "",
    /** Fecha de creación. */
    @Column(nullable = false)
    var date: LocalDateTime = LocalDateTime.now()
)
