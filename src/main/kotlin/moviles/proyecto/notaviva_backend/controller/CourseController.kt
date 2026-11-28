package moviles.proyecto.notaviva_backend.controller

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import moviles.proyecto.notaviva_backend.dto.*
import moviles.proyecto.notaviva_backend.exception.InputException
import moviles.proyecto.notaviva_backend.mapper.CourseMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.CourseService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI

/** Adapta cursos y progreso usando exclusivamente la identidad verificada del JWT. */
@RestController
@RequestMapping("/courses")
class CourseController(private val service: CourseService, private val mapper: CourseMapper,
                       private val currentUser: CurrentUser,
                       private val deletion: moviles.proyecto.notaviva_backend.service.CourseDeletionService) {
    /** @return Cursos propios o matriculados; query filtra por nombre. */
    @GetMapping
    fun findMyCourses(@RequestParam(required = false) @Size(max = 120) query: String?,
                      request: HttpServletRequest): List<CourseResponseDto> {
        rejectUserId(request)
        return service.findMyCourses(currentUser.id(), query).map(mapper::toCourseResponse)
    }

    /** @return Progreso del usuario autenticado en sus cursos. */
    @GetMapping("/progress")
    fun findProgress(request: HttpServletRequest): List<CourseProgressResponseDto> {
        rejectUserId(request)
        return service.findProgress(currentUser.id()).map(mapper::toProgressResponse)
    }

    /** @return Curso accesible identificado por path param. */
    @GetMapping("/{courseId}")
    fun findOne(@PathVariable @Positive courseId: Long): CourseResponseDto =
        mapper.toCourseResponse(service.findOne(courseId, currentUser.id()))

    /** @return 201 y Location del curso creado para el actor, sin aceptar createdBy del cliente. */
    @PostMapping
    fun create(@Valid @RequestBody request: CourseCreateDto): ResponseEntity<CourseResponseDto> {
        val course = service.create(request.name, currentUser.id())
        return ResponseEntity.created(URI.create("/courses/${course.id}")).body(mapper.toCourseResponse(course))
    }

    /** @return Curso renombrado solo por su creador. */
    @PutMapping("/{courseId}")
    fun rename(@PathVariable @Positive courseId: Long, @Valid @RequestBody request: CourseUpdateDto): CourseResponseDto =
        mapper.toCourseResponse(service.rename(courseId, request.name, currentUser.id()))

    /** Elimina el curso con todo su contenido; solo su creador. @return 204 sin cuerpo. */
    @DeleteMapping("/{courseId}")
    fun delete(@PathVariable @Positive courseId: Long): ResponseEntity<Void> {
        deletion.delete(courseId, currentUser.id())
        return ResponseEntity.noContent().build()
    }

    /** @return Cobertura del actor en un curso visible. */
    @GetMapping("/{courseId}/progress")
    fun courseProgress(@PathVariable @Positive courseId: Long): CourseProgressResponseDto =
        mapper.toProgressResponse(service.findCourseProgress(courseId, currentUser.id()))

    /** Rechaza explícitamente el contrato anterior para evitar consultas ambiguas. */
    private fun rejectUserId(request: HttpServletRequest) {
        if (request.parameterMap.containsKey("userId")) throw InputException("userId ya no se admite; la identidad proviene del JWT")
    }
}
