package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.persistencia.entidad.SolicitudEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Ambas vías de origen consultan la misma tabla y comparten la aprobación. */
public interface SolicitudRepository extends JpaRepository<SolicitudEntity, Long> {
    List<SolicitudEntity> findAllByOrderByIdDesc();
    List<SolicitudEntity> findBySucursalIdOrderByIdDesc(Long sucursalId);
    List<SolicitudEntity> findByEstadoOrderByIdDesc(EstadoSolicitud estado);
    List<SolicitudEntity> findBySucursalIdAndEstadoOrderByIdDesc(Long sucursalId, EstadoSolicitud estado);
}
