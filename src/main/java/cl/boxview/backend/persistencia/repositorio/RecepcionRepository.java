package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.persistencia.entidad.RecepcionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RecepcionRepository extends JpaRepository<RecepcionEntity, Long> {
    Optional<RecepcionEntity> findBySolicitud_Id(Long solicitudId);
}
