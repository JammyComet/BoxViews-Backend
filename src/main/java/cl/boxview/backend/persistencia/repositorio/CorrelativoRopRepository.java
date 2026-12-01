package cl.boxview.backend.persistencia.repositorio;

import cl.boxview.backend.persistencia.entidad.CorrelativoRopEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Correlativo centralizado para códigos ROP de nuevas fichas. */
public interface CorrelativoRopRepository extends JpaRepository<CorrelativoRopEntity, Long> { }
