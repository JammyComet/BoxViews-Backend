package cl.boxview.backend.persistencia.repositorio;
import cl.boxview.backend.persistencia.entidad.MinimoSucursalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface MinimoSucursalRepository extends JpaRepository<MinimoSucursalEntity,Long> {
    List<MinimoSucursalEntity> findBySucursalId(Long sid);
    Optional<MinimoSucursalEntity> findBySucursalIdAndProductoId(Long sid,Long pid);
}
