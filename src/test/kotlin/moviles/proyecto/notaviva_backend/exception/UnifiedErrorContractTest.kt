package moviles.proyecto.notaviva_backend.exception

import moviles.proyecto.notaviva_backend.studyai.*
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import tools.jackson.databind.json.JsonMapper
import kotlin.test.*

class UnifiedErrorContractTest {
    @Test fun `todos los errores de IA preservan el status y ambos alias`() {
        val handler = ApiExceptionHandler()
        val request = MockHttpServletRequest("POST", "/study-ai/courses/1/analyses")
        val mapper = JsonMapper.builder().build()
        val statuses = mapOf(StudyFailureKind.BAD_INPUT to 400, StudyFailureKind.NOT_FOUND to 404,
            StudyFailureKind.FORBIDDEN to 403, StudyFailureKind.CONFLICT to 409,
            StudyFailureKind.UNAVAILABLE to 503, StudyFailureKind.PROVIDER_ERROR to 502, StudyFailureKind.TIMEOUT to 504)
        statuses.forEach { (kind, status) ->
            val response = handler.study(StudyFailure(kind, "Mensaje seguro"), request)
            assertEquals(status, response.statusCode.value())
            val json = mapper.readTree(mapper.writeValueAsString(response.body))
            assertEquals(json["error"].asText(), json["message"].asText())
            assertEquals(status, json["status"].asInt())
            assertNotNull(json["fieldErrors"])
            assertEquals("no-store", response.headers.cacheControl)
        }
    }
    @Test fun `falta de archivo es error de entrada no error interno`() {
        val response = ApiExceptionHandler().missingPart(MockHttpServletRequest("POST", "/study-ai/courses/1/analyses"))
        assertEquals(400, response.statusCode.value())
        assertEquals("BAD_INPUT", response.body?.code)
    }
}
