package moviles.proyecto.notaviva_backend.setup
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.core.annotation.Order
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import javax.sql.DataSource
@Component
@Profile("test")
@Order(19)
class NV19TestSchema(private val dataSource:DataSource):ApplicationRunner {
    override fun run(args:org.springframework.boot.ApplicationArguments) {
        ResourceDatabasePopulator(ClassPathResource("NV19_study_completion.sql")).execute(dataSource)
    }
}
