package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.Valid
import moviles.proyecto.notaviva_backend.dto.*
import moviles.proyecto.notaviva_backend.mapper.AuthMapper
import moviles.proyecto.notaviva_backend.security.JwtTokenService
import moviles.proyecto.notaviva_backend.service.AuthService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/** Registro público y login con sesión JWT; no guarda sesiones en memoria. */
@RestController
@RequestMapping("/auth")
class AuthController(private val authService: AuthService, private val authMapper: AuthMapper,
                     private val tokens: JwtTokenService) {
    /** @return Token y perfil solo después de comprobar BCrypt y estado de cuenta. */
    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequestDto): ResponseEntity<SessionResponseDto> {
        val user = authService.login(request.email, request.password)
        val token = tokens.issue(user.id, user.credentialsVersion)
        return ResponseEntity.ok().header("Cache-Control", "no-store")
            .body(SessionResponseDto(token.value, "Bearer", token.expiresIn, authMapper.toResponse(user)))
    }

    /** @return Perfil de estudiante; registro no admite elegir ADMIN. */
    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequestDto): ResponseEntity<AuthResponseDto> {
        val user = authService.register(request.firstName, request.lastName, request.email, request.password)
        return ResponseEntity.status(HttpStatus.CREATED).body(authMapper.toResponse(user))
    }
}
