package moviles.proyecto.notaviva_backend.studyai

import jakarta.persistence.*
import moviles.proyecto.notaviva_backend.entity.Note
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

enum class AnalysisStatus {
    PROCESSING,
    COMPLETED,
    FAILED
}

enum class StudyFailureKind {
    BAD_INPUT,
    NOT_FOUND,
    FORBIDDEN,
    CONFLICT,
    UNAVAILABLE,
    PROVIDER_ERROR,
    TIMEOUT
}

/** Error de negocio; la capa HTTP decide el código de respuesta. */
class StudyFailure(
    val kind: StudyFailureKind,
    message: String
) : RuntimeException(message)

data class TopicSnapshot(
    val id: Long = 0,
    val name: String = ""
)

data class TranscribedPage(
    val number: Int = 0,
    val text: String = ""
)

data class CoveredTopic(
    val topicId: Long = 0,
    val evidence: String = ""
)

/** Cobertura de este apunte contra el temario capturado al analizar. */
data class AnalysisOutput(
    val pages: List<TranscribedPage> = emptyList(),
    val coveredTopics: List<CoveredTopic> = emptyList(),
    val missingTopicIds: List<Long> = emptyList(),
    val coveragePercent: Int = 0
)

data class StudyCard(
    val front: String = "",
    val back: String = ""
)

data class PracticeQuestion(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = ""
)

data class ReinforcementOutput(
    val topicId: Long = 0,
    val explanation: String = "",
    val cards: List<StudyCard> = emptyList(),
    val questions: List<PracticeQuestion> = emptyList()
)

/** Entrada interna: no depende de MultipartFile ni de controladores. */
data class StudyImage(
    val mimeType: String,
    val bytes: ByteArray
)

/** Extiende Note sin cambiar sus columnas ni sus JSON existentes. */
@Entity
@Table(
    name = "study_ai_analysis",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_study_ai_analysis_note",
            columnNames = ["note_id"]
        )
    ],
    indexes = [
        Index(
            name = "idx_study_ai_analysis_owner_course",
            columnList = "owner_id,course_id"
        )
    ]
)
class StudyAnalysis(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "note_id", nullable = true)
    var note: Note? = null,

    @Column(name = "course_id", nullable = false)
    var courseId: Long = 0,

    @Column(name = "owner_id", nullable = false)
    var ownerId: Long = 0,

    @Column(nullable = false, length = 120)
    var title: String = "",

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: AnalysisStatus = AnalysisStatus.PROCESSING,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "topic_snapshot", nullable = false, columnDefinition = "jsonb")
    var topicSnapshot: List<TopicSnapshot> = emptyList(),

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "analysis_result", columnDefinition = "jsonb")
    var result: AnalysisOutput? = null,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    var reinforcements: List<ReinforcementOutput> = emptyList(),

    @Column(name = "failure_message", length = 300)
    var failureMessage: String? = null,

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),

    @Version
    var version: Long = 0
)
