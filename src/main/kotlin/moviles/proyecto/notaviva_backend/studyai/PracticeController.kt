package moviles.proyecto.notaviva_backend.studyai
import moviles.proyecto.notaviva_backend.security.CurrentUser
import org.springframework.web.bind.annotation.*
@RestController
@RequestMapping("/study-ai")
class PracticeController(private val service: PracticeService,private val actor: CurrentUser) {
    @PostMapping("/analyses/{id}/practice") fun start(@PathVariable id: Long,@RequestBody body: StartPractice)=service.start(actor.id(),id,body)
    @GetMapping("/practice") fun history(@RequestParam(defaultValue="0") page: Int)=service.history(actor.id(),page)
    @GetMapping("/practice/{id}") fun get(@PathVariable id: String)=service.get(actor.id(),id)
    @PostMapping("/practice/{id}/answers") fun answer(@PathVariable id: String,@RequestBody body: PracticeAnswer)=service.answer(actor.id(),id,body)
}
