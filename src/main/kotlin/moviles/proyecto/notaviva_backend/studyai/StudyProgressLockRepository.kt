package moviles.proyecto.notaviva_backend.studyai

import jakarta.persistence.LockModeType
import moviles.proyecto.notaviva_backend.entity.User
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param
import java.util.Optional

/** Serializa las actualizaciones de cobertura de un usuario entre solicitudes. */
interface StudyProgressLockRepository : Repository<User, Long> {
    /** @return Usuario bloqueado durante la transacción de confirmación. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    fun lockById(@Param("id") id: Long): Optional<User>
}
