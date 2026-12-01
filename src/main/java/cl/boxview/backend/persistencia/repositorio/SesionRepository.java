package cl.boxview.backend.persistencia.repositorio;
import cl.boxview.backend.persistencia.entidad.SesionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface SesionRepository extends JpaRepository<SesionEntity,Long> {
    Optional<SesionEntity> findByTokenHash(String tokenHash);
}
