package moviles.proyecto.notaviva_backend.exception

import jakarta.servlet.http.HttpServletRequest
import moviles.proyecto.notaviva_backend.studyai.StudyFailure
import moviles.proyecto.notaviva_backend.studyai.StudyFailureKind
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import moviles.proyecto.notaviva_backend.dto.ApiErrorDto
import org.slf4j.LoggerFactory
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.ErrorResponseException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.servlet.resource.NoResourceFoundException

/** Traduce errores de negocio y de entrada a un contrato JSON compartido. */
@RestControllerAdvice
class ApiExceptionHandler {
    /** Logger sin cuerpos de requests ni valores rechazados. */
    private val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java)

    @ExceptionHandler(StudyFailure::class)
    fun study(e: StudyFailure, request: HttpServletRequest): ResponseEntity<ApiErrorDto> {
        val status = when (e.kind) {
            StudyFailureKind.BAD_INPUT -> 400
            StudyFailureKind.NOT_FOUND -> 404
            StudyFailureKind.FORBIDDEN -> 403
            StudyFailureKind.CONFLICT -> 409
            StudyFailureKind.UNAVAILABLE -> 503
            StudyFailureKind.PROVIDER_ERROR -> 502
            StudyFailureKind.TIMEOUT -> 504
        }
        return response(status, e.kind.name, e.message ?: "No se pudo procesar la solicitud", request)
    }

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun uploadTooLarge(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(413, "FILE_TOO_LARGE", "Cada archivo admite hasta 2 MiB y la solicitud hasta 7 MiB", request)

    @ExceptionHandler(MissingServletRequestPartException::class)
    fun missingPart(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(400, "BAD_INPUT", "Falta una parte obligatoria del formulario", request)

    @ExceptionHandler(ObjectOptimisticLockingFailureException::class)
    fun concurrentUpdate(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(409, "CONCURRENT_UPDATE", "El recurso cambió; consulte su estado antes de reintentar", request)

    /** Recurso inexistente. */
    @ExceptionHandler(MissingResourceException::class)
    fun notFound(e: MissingResourceException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(404, "NOT_FOUND", e.message ?: "Recurso no encontrado", request)

    /** Propiedad insuficiente o rol ausente, incluido rechazo a nivel de método. */
    @ExceptionHandler(ResourceAccessException::class, AccessDeniedException::class)
    fun forbidden(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(403, "FORBIDDEN", "No tiene permiso para esta operación", request)

    /** Conflicto de temario o material persistido. */
    @ExceptionHandler(ResourceConflictException::class)
    fun conflict(e: ResourceConflictException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(409, "RESOURCE_CONFLICT", e.message ?: "Conflicto con datos existentes", request)

    /** Fallo de identidad al extraer el contexto; los filtros usan SecurityErrorWriter. */
    @ExceptionHandler(AuthenticationException::class)
    fun identity(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(401, "AUTH_REQUIRED", "Se requiere una sesión válida", request)

    /** Credenciales inválidas o cuenta suspendida. */
    @ExceptionHandler(AuthException::class)
    fun authentication(e: AuthException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(401, "AUTH_FAILED", e.message ?: "No autorizado", request)

    /** Duplicado detectado por el servicio. */
    @ExceptionHandler(EmailAlreadyExistsException::class)
    fun duplicate(e: EmailAlreadyExistsException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(409, "EMAIL_EXISTS", e.message ?: "Correo duplicado", request)

    /** Regla de negocio de entrada, incluido el máximo de bytes de BCrypt. */
    @ExceptionHandler(InputException::class)
    fun input(e: InputException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(400, "INVALID_INPUT", e.message ?: "Datos inválidos", request)

    /** Validación del DTO sin incluir el contenido rechazado. */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(e: MethodArgumentNotValidException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(400, "VALIDATION_ERROR", "Revise los campos enviados", request,
            e.bindingResult.fieldErrors.associate { it.field to (it.defaultMessage ?: "Valor inválido") })

    /** Errores de validación sobre parámetros de métodos. */
    @ExceptionHandler(HandlerMethodValidationException::class)
    fun methodValidation(e: HandlerMethodValidationException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(e.statusCode.value(), "VALIDATION_ERROR", "Parámetros inválidos", request)

    /** JSON inválido o campos obligatorios ausentes en el cuerpo. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(400, "INVALID_JSON", "El cuerpo JSON es inválido o incompleto", request)

    /** Query param obligatorio ausente o con tipo incorrecto. */
    @ExceptionHandler(MissingServletRequestParameterException::class, MethodArgumentTypeMismatchException::class)
    fun parameter(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(400, "INVALID_PARAMETER", "Falta un parámetro o su tipo es incorrecto", request)

    /** La restricción SQL es la última defensa frente a registros concurrentes. */
    @ExceptionHandler(DataIntegrityViolationException::class)
    fun integrity(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(409, "DATA_CONFLICT", "La operación entra en conflicto con datos existentes", request)

    /** Mantiene el código de errores HTTP propios del framework. */
    @ExceptionHandler(ErrorResponseException::class)
    fun framework(e: ErrorResponseException, request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(e.statusCode.value(), "HTTP_ERROR", "No se pudo procesar la solicitud", request)

    /** Ruta inexistente; evita transformarla en un 500. */
    @ExceptionHandler(NoResourceFoundException::class)
    fun missing(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(404, "NOT_FOUND", "Recurso no encontrado", request)

    /** Método no disponible para una ruta existente. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun method(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(405, "METHOD_NOT_ALLOWED", "Método HTTP no permitido", request)

    /** Tipo de contenido distinto al admitido. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
    fun media(request: HttpServletRequest): ResponseEntity<ApiErrorDto> =
        response(415, "UNSUPPORTED_MEDIA_TYPE", "Tipo de contenido no admitido", request)

    /** Fallo inesperado; no expone detalles técnicos al cliente. */
    @ExceptionHandler(Exception::class)
    fun unexpected(e: Exception, request: HttpServletRequest): ResponseEntity<ApiErrorDto> {
        logger.error("Fallo interno de tipo {} en {}", e.javaClass.simpleName, request.requestURI)
        return response(500, "INTERNAL_ERROR", "Ocurrió un error interno", request)
    }

    /** Construye la respuesta JSON con estado y ruta coherentes. */
    private fun response(status: Int, code: String, message: String, request: HttpServletRequest,
                         fields: Map<String, String> = emptyMap()): ResponseEntity<ApiErrorDto> =
        ResponseEntity.status(status).header("Cache-Control", "no-store").body(ApiErrorDto(status, code, message, request.requestURI, fields))
}
