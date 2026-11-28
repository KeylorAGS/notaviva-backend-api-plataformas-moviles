package moviles.proyecto.notaviva_backend.controller

import jakarta.validation.Valid
import jakarta.validation.constraints.Positive
import moviles.proyecto.notaviva_backend.dto.SyllabusImportResponseDto
import moviles.proyecto.notaviva_backend.dto.SyllabusPreviewResponseDto
import moviles.proyecto.notaviva_backend.dto.SyllabusTopicsRequestDto
import moviles.proyecto.notaviva_backend.security.CurrentUser
import moviles.proyecto.notaviva_backend.service.SyllabusService
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

/** Importación del temario en dos pasos: vista previa del texto y confirmación de temas (mockups 14-15). */
@RestController
@RequestMapping("/courses/{courseId}/syllabus")
class SyllabusController(private val service: SyllabusService, private val currentUser: CurrentUser) {
    /** @return texto extraído del PDF/TXT para que el dueño elija los temas. */
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun preview(@PathVariable @Positive courseId: Long, @RequestPart("file") file: MultipartFile): SyllabusPreviewResponseDto =
        SyllabusPreviewResponseDto(service.preview(courseId, currentUser.id(), file.bytes, file.contentType))

    /** @return cantidad de temas creados. */
    @PostMapping("/topics")
    fun importTopics(@PathVariable @Positive courseId: Long,
                     @Valid @RequestBody request: SyllabusTopicsRequestDto): SyllabusImportResponseDto =
        SyllabusImportResponseDto(service.importTopics(courseId, currentUser.id(), request.names))
}
