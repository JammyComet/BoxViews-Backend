package cl.boxview.backend.persistencia.repositorio;
import cl.boxview.backend.persistencia.entidad.UsuarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface UsuarioRepository extends JpaRepository<UsuarioEntity,Long> {
    Optional<UsuarioEntity> findByCorreoIgnoreCase(String correo);
}
