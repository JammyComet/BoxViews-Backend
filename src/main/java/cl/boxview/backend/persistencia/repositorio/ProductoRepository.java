package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Productos activos visibles en catálogo; las fichas pendientes se almacenan aparte por estado. */
public interface ProductoRepository extends JpaRepository<ProductoEntity, Long> {
    Optional<ProductoEntity> findByCodigo(String codigo);
    Optional<ProductoEntity> findByQrVinculado(String qrVinculado);
    boolean existsByCodigo(String codigo);
    boolean existsByQrVinculadoAndIdNot(String qrVinculado, Long id);
    boolean existsBySucursalRegistroIdAndNombreIgnoreCase(Long sucursalRegistroId, String nombre);
    List<ProductoEntity> findByPendienteCatalogoFalseOrderByNombreAsc();
}
