package moviles.proyecto.notaviva_backend.security

import jakarta.servlet.DispatcherType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler

/** Protege la API con Bearer JWT, sin sesiones HTTP ni login por formulario. */
@Configuration
class SecurityConfiguration {
    /** @return Entry point JSON para token ausente, inválido, vencido o cuenta suspendida. */
    @Bean
    fun authenticationEntryPoint(errors: SecurityErrorWriter): AuthenticationEntryPoint =
        AuthenticationEntryPoint { request, response, _ ->
            errors.write(request, response, 401, "AUTH_REQUIRED", "Se requiere una sesión válida")
        }

    /** @return Handler JSON para usuarios autenticados sin el rol requerido. */
    @Bean
    fun accessDeniedHandler(errors: SecurityErrorWriter): AccessDeniedHandler =
        AccessDeniedHandler { request, response, _ ->
            errors.write(request, response, 403, "FORBIDDEN", "No tiene permiso para esta operación")
        }

    /** @return Cadena que aplica autenticación y rol; propiedad se valida en servicios. */
    @Bean
    fun securityFilterChain(http: HttpSecurity, converter: DatabaseJwtAuthenticationConverter,
                            entryPoint: AuthenticationEntryPoint, denied: AccessDeniedHandler): SecurityFilterChain {
        http.csrf { it.disable() }
            .httpBasic { it.disable() }
            .formLogin { it.disable() }
            .requestCache { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { rules ->
                rules.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers(HttpMethod.GET, "/health", "/ready").permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/register", "/auth/recovery/request", "/auth/recovery/confirm").permitAll()
                    .requestMatchers("/admin/**").hasRole("ADMIN")
                    .anyRequest().authenticated()
            }
            .exceptionHandling { it.authenticationEntryPoint(entryPoint).accessDeniedHandler(denied) }
            .oauth2ResourceServer { resource ->
                resource.authenticationEntryPoint(entryPoint).accessDeniedHandler(denied)
                    .jwt { it.jwtAuthenticationConverter(converter) }
            }
        return http.build()
    }
}
