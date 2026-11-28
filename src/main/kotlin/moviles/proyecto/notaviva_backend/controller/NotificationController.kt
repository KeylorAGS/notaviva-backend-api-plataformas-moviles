package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Positive
import moviles.proyecto.notaviva_backend.dto.NotificationPageResponseDto
import moviles.proyecto.notaviva_backend.dto.NotificationReadResponseDto
import moviles.proyecto.notaviva_backend.mapper.CommunityMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.NotificationService
import org.springframework.web.bind.annotation.*

/** Bandeja de avisos del usuario autenticado (mockups 10-11). */
@RestController
@RequestMapping("/notifications")
class NotificationController(private val service: NotificationService, private val mapper: CommunityMapper,
    private val currentUser: CurrentUser) {
    /** Query params filtran/paginan la colección. @return avisos propios + total sin leer. */
    @GetMapping
    fun list(@RequestParam(defaultValue = "0") @Min(0) page: Int,
             @RequestParam(defaultValue = "false") unread: Boolean): NotificationPageResponseDto =
        mapper.toResponse(service.page(currentUser.id(), page, unread))

    /** Path param identifica el aviso. @return confirmación; 404 si no es del usuario. */
    @PatchMapping("/{notificationId}/read")
    fun markRead(@PathVariable @Positive notificationId: Long): NotificationReadResponseDto {
        service.markRead(currentUser.id(), notificationId)
        return NotificationReadResponseDto(read = true)
    }
}
