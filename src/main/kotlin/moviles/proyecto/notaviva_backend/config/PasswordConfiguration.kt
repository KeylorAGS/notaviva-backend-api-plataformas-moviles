package moviles.proyecto.notaviva_backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

/** Expone BCrypt sin activar todavía filtros HTTP de Spring Security. */
@Configuration
class PasswordConfiguration {
    /** @return Encoder con salt aleatorio y costo 12. */
    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)
}
