package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import moviles.proyecto.notaviva_backend.dto.*
import moviles.proyecto.notaviva_backend.mapper.AdminUserMapper
import moviles.proyecto.notaviva_backend.mapper.CommunityMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.AdminCourseService
import moviles.proyecto.notaviva_backend.service.StatisticsService
import org.springframework.web.bind.annotation.*

/**
 * Panel admin (mockups 43-44 + moderación de temarios). Las rutas bajo /admin exigen ROLE_ADMIN en SecurityConfiguration
 * y los servicios lo verifican otra vez.
 */
@RestController
@RequestMapping("/admin")
class AdminPanelController(
    private val statistics: StatisticsService,
    private val courses: AdminCourseService,
    private val mapper: CommunityMapper,
    private val userMapper: AdminUserMapper,
    private val currentUser: CurrentUser
) {
    /** @return métricas globales del dashboard. */
    @GetMapping("/metrics")
    fun metrics(): AdminMetricsResponseDto = mapper.toResponse(statistics.forAdmin(currentUser.id()))

    /** Query param q filtra por nombre o correo. @return cuentas paginadas. */
    @GetMapping("/directory")
    fun directory(@RequestParam(defaultValue = "") @Size(max = 100) q: String,
                  @RequestParam(defaultValue = "0") @Min(0) page: Int): List<AdminUserResponseDto> =
        courses.searchUsers(currentUser.id(), q, page).map(userMapper::toResponse)

    /** Query param syllabusStatus filtra la colección (p. ej. ?syllabusStatus=pending). */
    @GetMapping("/courses")
    fun courses(@RequestParam(required = false) syllabusStatus: String?,
                @RequestParam(defaultValue = "0") @Min(0) page: Int): List<AdminCourseResponseDto> =
        courses.list(currentUser.id(), syllabusStatus, page).map { mapper.toResponse(it) }

    /** Path param identifica el curso; el cuerpo trae la decisión. @return curso moderado. */
    @PatchMapping("/courses/{courseId}/syllabus-status")
    fun moderate(@PathVariable @Positive courseId: Long,
                 @Valid @RequestBody request: SyllabusStatusRequestDto): AdminCourseResponseDto =
        mapper.toResponse(courses.setSyllabusStatus(currentUser.id(), courseId, request.status))
}
