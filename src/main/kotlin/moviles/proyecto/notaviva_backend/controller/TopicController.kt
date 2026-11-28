package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.Valid
import jakarta.validation.constraints.Positive
import moviles.proyecto.notaviva_backend.dto.*
import moviles.proyecto.notaviva_backend.mapper.TopicMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.TopicService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI

/** Entrada HTTP del temario manual; todas las operaciones comprueban propiedad o matrícula. */
@RestController
class TopicController(private val service: TopicService, private val mapper: TopicMapper,
    private val currentUser: CurrentUser) {
    /** @return Temas del curso visible. */
    @GetMapping("/courses/{courseId}/topics")
    fun list(@PathVariable @Positive courseId: Long): List<TopicResponseDto> =
        service.findByCourse(courseId, currentUser.id()).map(mapper::toResponse)

    /** @return Tema individual tras comprobar acceso al curso. */
    @GetMapping("/topics/{topicId}")
    fun findOne(@PathVariable @Positive topicId: Long): TopicResponseDto =
        mapper.toResponse(service.findOne(topicId, currentUser.id()))

    /** @return 201 con el tema creado por el dueño del curso. */
    @PostMapping("/courses/{courseId}/topics")
    fun create(@PathVariable @Positive courseId: Long, @Valid @RequestBody request: TopicRequestDto): ResponseEntity<TopicResponseDto> {
        val topic = service.create(courseId, request.name, currentUser.id())
        return ResponseEntity.created(URI.create("/topics/${topic.id}")).body(mapper.toResponse(topic))
    }

    /** @return Tema actualizado si todavía no invalida análisis previos. */
    @PutMapping("/topics/{topicId}")
    fun rename(@PathVariable @Positive topicId: Long, @Valid @RequestBody request: TopicRequestDto): TopicResponseDto =
        mapper.toResponse(service.rename(topicId, request.name, currentUser.id()))

    /** Elimina un tema del temario mientras el curso no tenga apuntes. @return 204 sin cuerpo. */
    @DeleteMapping("/topics/{topicId}")
    fun delete(@PathVariable @Positive topicId: Long): ResponseEntity<Void> {
        service.delete(topicId, currentUser.id())
        return ResponseEntity.noContent().build()
    }
}
