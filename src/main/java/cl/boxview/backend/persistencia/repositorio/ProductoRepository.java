package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

/** Productos activos visibles en catálogo; las fichas pendientes se almacenan aparte por estado. */
public interface ProductoRepository extends JpaRepository<ProductoEntity, Long> {
    Optional<ProductoEntity> findByCodigo(String codigo);
    Optional<ProductoEntity> findByQrVinculado(String qrVinculado);
    boolean existsByCodigo(String codigo);
    boolean existsByQrVinculadoAndIdNot(String qrVinculado, Long id);
    boolean existsBySucursalRegistroIdAndNombreIgnoreCase(Long sucursalRegistroId, String nombre);
    /** Only currently usable products appear in the common catalog. */
    @Query("select p from ProductoEntity p where p.pendienteCatalogo = false "
         + "and (p.activo is null or p.activo = true) order by p.nombre asc")
    List<ProductoEntity> findByPendienteCatalogoFalseOrderByNombreAsc();

    /** Administrative view: includes deactivated, never unpublished pending products. */
    @Query("select p from ProductoEntity p where p.pendienteCatalogo = false order by p.nombre asc")
    List<ProductoEntity> listarCatalogoConInactivos();

    /** Admin only sees disabled products registered for their own branch. */
    List<ProductoEntity> findByPendienteCatalogoFalseAndSucursalRegistroIdOrderByNombreAsc(Long sucursalRegistroId);

    boolean existsBySucursalRegistroIdAndNombreIgnoreCaseAndIdNot(
            Long sucursalRegistroId, String nombre, Long id);
}
