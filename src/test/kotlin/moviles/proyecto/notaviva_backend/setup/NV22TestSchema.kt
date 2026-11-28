package moviles.proyecto.notaviva_backend.setup

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.core.annotation.Order
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.stereotype.Component
import javax.sql.DataSource

/** Aplica la migración NV22 (intentos por código) en la BD de pruebas, después de NV20. */
@Component
@Profile("test")
@Order(22)
class NV22TestSchema(private val dataSource: DataSource) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        ResourceDatabasePopulator(ClassPathResource("NV22_account_otp.sql")).execute(dataSource)
    }
}
