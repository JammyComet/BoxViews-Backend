package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.persistencia.entidad.ExistenciaEntity;
import cl.boxview.backend.persistencia.entidad.TipoUbicacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExistenciaRepository extends JpaRepository<ExistenciaEntity, Long> {
    Optional<ExistenciaEntity> findByProducto_IdAndSucursalIdAndTipoUbicacionAndUbicacionId(
            Long productoId, Long sucursalId, TipoUbicacion tipoUbicacion, Long ubicacionId);
    List<ExistenciaEntity> findBySucursalIdOrderByIdAsc(Long sucursalId);
}
