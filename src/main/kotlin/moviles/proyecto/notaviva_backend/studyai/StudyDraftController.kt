package moviles.proyecto.notaviva_backend.studyai
import moviles.proyecto.notaviva_backend.security.CurrentUser
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import org.springframework.http.ResponseEntity
import org.springframework.http.MediaType

@RestController
@RequestMapping("/study-ai")
class StudyDraftController(private val service: StudyDraftService,private val actor: CurrentUser) {
    @PostMapping("/courses/{courseId}/drafts",consumes=["multipart/form-data"])
    fun create(@PathVariable courseId: Long,@RequestParam title: String,@RequestPart("images") images: List<MultipartFile>): DraftView {
        if(images.size !in 1..3 || images.any { it.isEmpty || it.size>StudyAiPolicy.MAX_FILE_BYTES })
            throw StudyFailure(StudyFailureKind.BAD_INPUT,"Adjuntá de 1 a 3 imágenes de hasta 2 MiB")
        return service.create(actor.id(),courseId,title,images.map { StudyImage(it.contentType.orEmpty(),it.bytes) })
    }
    @GetMapping("/courses/{courseId}/drafts") fun list(@PathVariable courseId: Long)=service.list(actor.id(),courseId)
    @GetMapping("/drafts/{id}") fun get(@PathVariable id: String)=service.get(actor.id(),id)
    @PostMapping("/drafts/{id}/confirm") fun confirm(@PathVariable id: String,@RequestBody request: ConfirmDraft)=
        service.confirm(actor.id(),id,request.pages).let { it.copy(reinforcements=it.reinforcements.map { r -> r.copy(questions=r.questions.map { q -> q.copy(correctIndex=-1,explanation="") }) }) }
    @GetMapping("/drafts/{id}/images/{page}")
    fun image(@PathVariable id: String,@PathVariable page: Int): ResponseEntity<ByteArray> {
        val (mime,bytes)=service.image(actor.id(),id,page)
        return ResponseEntity.ok().header("Cache-Control","no-store").contentType(MediaType.parseMediaType(mime)).body(bytes)
    }
}
