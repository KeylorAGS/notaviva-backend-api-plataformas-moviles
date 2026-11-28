package moviles.proyecto.notaviva_backend.ops

import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** Respuesta pública mínima, sin credenciales, versiones ni nombres de servidor. */
data class AvailabilityResponse(val status: String)

/** Expone vida del proceso y preparación local sin abrir recursos privados. */
@RestController
class AvailabilityController(private val service: AvailabilityService) {
    /** @return Vida del servidor; usado por el health check de Render. */
    @GetMapping("/health")
    fun health(): ResponseEntity<AvailabilityResponse> = ResponseEntity.ok()
        .cacheControl(CacheControl.noStore()).body(AvailabilityResponse("UP"))

    /** @return Preparación local, 503 si falta BD o configuración de IA. */
    @GetMapping("/ready")
    fun ready(): ResponseEntity<AvailabilityResponse> {
        val ready = service.ready()
        return ResponseEntity.status(if (ready) 200 else 503)
            .cacheControl(CacheControl.noStore())
            .body(AvailabilityResponse(if (ready) "UP" else "DOWN"))
    }
}
