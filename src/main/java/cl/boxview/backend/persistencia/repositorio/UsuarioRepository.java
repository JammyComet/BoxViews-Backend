package cl.boxview.backend.persistencia.repositorio;
import cl.boxview.backend.persistencia.entidad.UsuarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
public interface UsuarioRepository extends JpaRepository<UsuarioEntity,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UsuarioEntity u where u.id = :id")
    Optional<UsuarioEntity> bloquearPorId(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UsuarioEntity u where lower(u.correo) = lower(:correo)")
    Optional<UsuarioEntity> bloquearPorCorreo(@Param("correo") String correo);
    Optional<UsuarioEntity> findByCorreoIgnoreCase(String correo);
}
