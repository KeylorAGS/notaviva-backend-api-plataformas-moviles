package moviles.proyecto.notaviva_backend.exception

/** Excepción de negocio para errores de autenticación — el Controller la traduce a 401. */
class AuthException(message: String) : RuntimeException(message)

/** El correo ya existe al intentar registrarse — el Controller la traduce a 409. */
class EmailAlreadyExistsException(message: String) : RuntimeException(message)