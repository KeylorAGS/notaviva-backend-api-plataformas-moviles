package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import moviles.proyecto.notaviva_backend.dto.*
import moviles.proyecto.notaviva_backend.mapper.AdminUserMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.AdminUserService
import org.springframework.web.bind.annotation.*

/** Endpoints protegidos por ADMIN para 44 Gestión usuarios. */
@RestController
@RequestMapping("/admin/users")
class AdminUserController(private val service: AdminUserService, private val mapper: AdminUserMapper,
    private val currentUser: CurrentUser) {
    /** @return Página de cuentas; page empieza en cero y size tiene máximo cien. */
    @GetMapping
    fun list(@RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int): List<AdminUserResponseDto> =
        service.list(currentUser.id(), page, size).map(mapper::toResponse)

    /** @return Cuenta suspendida o reactivada; los tokens se revisan contra la BD en cada request. */
    @PatchMapping("/{userId}/enabled")
    fun setEnabled(@PathVariable @Positive userId: Long,
        @Valid @RequestBody request: UserEnabledRequestDto): AdminUserResponseDto =
        mapper.toResponse(service.setEnabled(currentUser.id(), userId, checkNotNull(request.enabled)))
}
