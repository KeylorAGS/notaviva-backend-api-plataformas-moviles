package moviles.proyecto.notaviva_backend.exception

/** El recurso solicitado no existe. */
class MissingResourceException(message: String) : RuntimeException(message)
/** El usuario no tiene acceso al recurso o a la operación. */
class ResourceAccessException(message: String) : RuntimeException(message)
/** La operación contradice datos existentes. */
class ResourceConflictException(message: String) : RuntimeException(message)
