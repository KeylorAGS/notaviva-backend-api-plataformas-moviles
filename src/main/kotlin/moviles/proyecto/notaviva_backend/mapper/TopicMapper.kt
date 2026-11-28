package moviles.proyecto.notaviva_backend.mapper

import moviles.proyecto.notaviva_backend.dto.TopicResponseDto
import moviles.proyecto.notaviva_backend.entity.Topic
import org.springframework.stereotype.Component

/** Evita exponer la entidad y sus futuras claves de corrección. */
@Component
class TopicMapper {
    /** @return Identificadores y nombre del tema. */
    fun toResponse(topic: Topic): TopicResponseDto =
        TopicResponseDto(topic.id, checkNotNull(topic.course).id, topic.name)
}
