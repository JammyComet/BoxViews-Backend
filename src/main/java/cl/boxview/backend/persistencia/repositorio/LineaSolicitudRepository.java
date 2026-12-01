package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.persistencia.entidad.LineaSolicitudEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LineaSolicitudRepository extends JpaRepository<LineaSolicitudEntity, Long> {
    List<LineaSolicitudEntity> findBySolicitud_Id(Long solicitudId);
}
