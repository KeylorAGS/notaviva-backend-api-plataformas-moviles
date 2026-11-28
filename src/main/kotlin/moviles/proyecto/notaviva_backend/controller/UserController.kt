package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.Valid
import moviles.proyecto.notaviva_backend.dto.DeleteAccountRequestDto
import moviles.proyecto.notaviva_backend.dto.UpdateProfileRequestDto
import moviles.proyecto.notaviva_backend.service.AccountDeletionService
import org.springframework.http.ResponseEntity
import moviles.proyecto.notaviva_backend.dto.AuthResponseDto
import moviles.proyecto.notaviva_backend.mapper.AuthMapper
import moviles.proyecto.notaviva_backend.security.CurrentUser
import org.springframework.web.bind.annotation.*
import moviles.proyecto.notaviva_backend.service.UserProfileService

/** Expone el perfil propio; no acepta otro identificador de usuario. */
@RestController
@RequestMapping("/users")
class UserController(private val service: UserProfileService, private val mapper: AuthMapper,
    private val currentUser: CurrentUser, private val accountDeletion: AccountDeletionService) {
    /** @return Perfil público del token actual. */
    @GetMapping("/me")
    fun me(): AuthResponseDto = mapper.toResponse(service.findMe(currentUser.id()))

    @PutMapping("/me")
    fun update(@Valid @RequestBody request: UpdateProfileRequestDto): AuthResponseDto =
        mapper.toResponse(service.updateMe(currentUser.id(), request.firstName, request.lastName))

    /** Elimina la cuenta propia y todos sus datos tras confirmar la contraseña. @return 204 sin cuerpo. */
    @DeleteMapping("/me")
    fun delete(@Valid @RequestBody request: DeleteAccountRequestDto): ResponseEntity<Void> {
        accountDeletion.delete(currentUser.id(), request.password)
        return ResponseEntity.noContent().build()
    }
}
