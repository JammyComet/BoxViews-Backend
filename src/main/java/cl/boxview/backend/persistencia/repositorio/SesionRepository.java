package cl.boxview.backend.persistencia.repositorio;
import cl.boxview.backend.persistencia.entidad.SesionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface SesionRepository extends JpaRepository<SesionEntity,Long> {
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update SesionEntity s set s.revocada = true where s.usuarioId = :id and s.revocada = false")
    int revocarTodas(@Param("id") Long id);
    Optional<SesionEntity> findByTokenHash(String tokenHash);
}
