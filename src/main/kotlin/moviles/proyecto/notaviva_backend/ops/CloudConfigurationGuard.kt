package moviles.proyecto.notaviva_backend.ops

import org.springframework.beans.factory.config.BeanFactoryPostProcessor
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory
import org.springframework.context.EnvironmentAware
import org.springframework.context.annotation.Profile
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component

/** Rechaza opciones cloud peligrosas antes de crear los beans de persistencia. */
@Component
@Profile("cloud")
class CloudConfigurationGuard : BeanFactoryPostProcessor, EnvironmentAware {
    private lateinit var environment: Environment

    /** Conserva acceso a propiedades sin registrar sus valores. */
    override fun setEnvironment(environment: Environment) { this.environment = environment }

    /** Valida parámetros antes de que Hibernate pueda aplicar DDL. */
    override fun postProcessBeanFactory(beanFactory: ConfigurableListableBeanFactory) {
        val url = environment.getRequiredProperty("spring.datasource.url")
        val mode = environment.getProperty("spring.jpa.hibernate.ddl-auto", "validate")
        require(url.startsWith("jdbc:postgresql://")) { "DB_URL debe ser JDBC PostgreSQL" }
        require(Regex("[?&]sslmode=(require|verify-ca|verify-full)(&|$)").containsMatchIn(url)) {
            "Cloud requiere sslmode=require o una verificación TLS más estricta"
        }
        require(mode in setOf("validate", "update")) { "Cloud admite validate o bootstrap update; nunca create/drop" }
        require(environment.getRequiredProperty("spring.datasource.username").isNotBlank()) { "Falta DB_USER" }
        require(environment.getRequiredProperty("spring.datasource.password").isNotBlank()) { "Falta DB_PASSWORD" }
        val key = environment.getProperty("GEMINI_API_KEY", "")
        val model = environment.getProperty("GEMINI_MODEL", "")
        require(key.isNotBlank() && model.matches(Regex("[A-Za-z0-9._-]+"))) {
            "Configure GEMINI_API_KEY y GEMINI_MODEL"
        }
    }
}
