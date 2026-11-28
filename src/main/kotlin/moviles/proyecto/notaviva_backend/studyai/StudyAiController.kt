package moviles.proyecto.notaviva_backend.studyai

import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.net.URI

data class ReinforcementRequest(
    val topicId: Long? = null
)

data class StudyAnalysisResponse(
    val id: Long,
    val noteId: Long?,
    val courseId: Long,
    val title: String,
    val status: AnalysisStatus,
    val topics: List<TopicSnapshot>,
    val result: AnalysisOutput?,
    val reinforcements: List<ReinforcementOutput>,
    val failureMessage: String?,
    val createdAt: String
)

@RestController
@RequestMapping("/study-ai")
class StudyAiController(
    private val service: StudyAiService
) {
    @PostMapping(
        "/courses/{courseId}/analyses",
        consumes = [MediaType.MULTIPART_FORM_DATA_VALUE]
    )
    fun analyze(
        @PathVariable courseId: Long,
        @RequestParam title: String,
        @RequestPart("images") files: List<MultipartFile>
    ): ResponseEntity<StudyAnalysisResponse> {
        val actorId = actorId()

        if (files.size !in 1..StudyAiPolicy.MAX_IMAGES) {
            throw StudyFailure(
                StudyFailureKind.BAD_INPUT,
                "Envíe entre 1 y 3 imágenes"
            )
        }

        val images = files.map { file ->
            if (file.isEmpty ||
                file.size > StudyAiPolicy.MAX_FILE_BYTES.toLong()
            ) {
                throw StudyFailure(
                    StudyFailureKind.BAD_INPUT,
                    "Cada imagen debe pesar entre 1 byte y 2 MiB"
                )
            }

            StudyImage(
                mimeType = file.contentType.orEmpty(),
                bytes = file.bytes
            )
        }

        val analysis = service.analyze(
            courseId,
            actorId,
            title,
            images
        )

        return ResponseEntity
            .created(URI.create("/study-ai/analyses/${analysis.id}"))
            .cacheControl(CacheControl.noStore())
            .body(response(analysis))
    }

    @GetMapping("/courses/{courseId}/analyses")
    fun list(
        @PathVariable courseId: Long,
        @RequestParam(defaultValue = "0") page: Int
    ): ResponseEntity<List<StudyAnalysisResponse>> {
        val analyses = service.findByCourse(
            courseId,
            actorId(),
            page
        )

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(analyses.map(::response))
    }

    /** Elimina un análisis propio (con sus prácticas y su apunte) y recalcula el progreso del curso. */
    @DeleteMapping("/analyses/{analysisId}")
    fun delete(@PathVariable analysisId: Long): ResponseEntity<Void> {
        service.delete(analysisId, actorId())
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build()
    }

    @GetMapping("/analyses/{analysisId}")
    fun findOne(
        @PathVariable analysisId: Long
    ): ResponseEntity<StudyAnalysisResponse> {
        val analysis = service.findOne(
            analysisId,
            actorId()
        )

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(response(analysis))
    }

    @PostMapping("/analyses/{analysisId}/reinforcements")
    fun reinforce(
        @PathVariable analysisId: Long,
        @RequestBody request: ReinforcementRequest
    ): ResponseEntity<ReinforcementOutput> {
        val topicId = request.topicId

        if (topicId == null || topicId <= 0) {
            throw StudyFailure(
                StudyFailureKind.BAD_INPUT,
                "Indique un topicId positivo"
            )
        }

        val output = service.reinforce(
            analysisId,
            actorId(),
            topicId
        )

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(publicReinforcement(output))
    }

    private fun publicReinforcement(value: ReinforcementOutput) = value.copy(
        questions = value.questions.map { it.copy(correctIndex = -1, explanation = "") })

    private fun actorId(): Long {
        val authentication = SecurityContextHolder
            .getContext()
            .authentication

        val jwt = authentication?.principal as? Jwt
        val id = jwt?.subject?.toLongOrNull()

        if (authentication?.isAuthenticated != true ||
            id == null || id <= 0
        ) {
            throw AuthenticationCredentialsNotFoundException(
                "Se requiere un JWT válido"
            )
        }

        return id
    }

    private fun response(view: AnalysisView): StudyAnalysisResponse {
        return StudyAnalysisResponse(
            id = view.id,
            noteId = view.noteId,
            courseId = view.courseId,
            title = view.title,
            status = view.status,
            topics = view.topics,
            result = view.result,
            reinforcements = view.reinforcements.map(::publicReinforcement),
            failureMessage = view.failureMessage,
            createdAt = view.createdAt
        )
    }
}
