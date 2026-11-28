package moviles.proyecto.notaviva_backend.controller

import moviles.proyecto.notaviva_backend.dto.UserStatisticsResponseDto
import moviles.proyecto.notaviva_backend.mapper.CommunityMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.StatisticsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** Estadísticas del propio usuario; "me" sale del JWT, nunca de un parámetro. */
@RestController
class StatisticsController(private val service: StatisticsService, private val mapper: CommunityMapper,
    private val currentUser: CurrentUser) {
    /** @return cursos, análisis, prácticas y promedio del usuario. */
    @GetMapping("/users/me/statistics")
    fun mine(): UserStatisticsResponseDto = mapper.toResponse(service.forUser(currentUser.id()))
}
