package moviles.proyecto.notaviva_backend.exception

/** Datos de negocio inválidos; el adaptador HTTP los traducirá a 400. */
class InputException(message: String) : RuntimeException(message)
