package moviles.proyecto.notaviva_backend.config

import moviles.proyecto.notaviva_backend.service.SeedService
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile

/** Configuración externa para datos iniciales; las cuentas están desactivadas por defecto. */
@ConfigurationProperties(prefix = "notaviva.seed")
data class SeedProperties(
    /** Activa la creación de un administrador si todavía no existe. */
    var adminEnabled: Boolean = false,
    /** Correo del administrador inicial. */
    var adminEmail: String = "",
    /** Contraseña inicial recibida del entorno, nunca escrita en el repositorio. */
    var adminPassword: String = "",
    /** Activa una cuenta y un curso de demostración. */
    var demoEnabled: Boolean = false,
    /** Correo de la estudiante de demostración. */
    var demoEmail: String = "maria@una.ac.cr",
    /** Contraseña de demostración recibida del entorno. */
    var demoPassword: String = ""
)

/** Ejecuta la carga inicial al arrancar; no interviene en las pruebas. */
@Configuration
@EnableConfigurationProperties(SeedProperties::class)
class SeedConfiguration {
    /** @return Ejecutor que delega la transacción al servicio. */
    @Bean
    @Profile("!test")
    fun initializeDatabase(service: SeedService): ApplicationRunner = ApplicationRunner { service.initialize() }
}
