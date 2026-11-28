package moviles.proyecto.notaviva_backend.security

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import moviles.proyecto.notaviva_backend.dto.ApiErrorDto
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

/** Escribe el mismo contrato JSON desde filtros, antes de llegar a los Controllers. */
@Component
class SecurityErrorWriter(private val mapper: JsonMapper) {
    /** Responde sin detalles del token ni credenciales. */
    fun write(request: HttpServletRequest, response: HttpServletResponse, status: Int, code: String, message: String) {
        response.status = status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = "UTF-8"
        response.setHeader("Cache-Control", "no-store")
        if (status == 401) response.setHeader("WWW-Authenticate", "Bearer")
        mapper.writeValue(response.outputStream, ApiErrorDto(status, code, message, request.requestURI))
    }
}
