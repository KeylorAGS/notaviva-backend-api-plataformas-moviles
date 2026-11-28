package moviles.proyecto.notaviva_backend.studyai

import jakarta.servlet.MultipartConfigElement
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class StudyAiUploadConfiguration {
    @Bean
    fun multipartConfigElement(): MultipartConfigElement {
        return MultipartConfigElement(
            "",
            2L * 1024 * 1024,
            7L * 1024 * 1024,
            0
        )
    }
}