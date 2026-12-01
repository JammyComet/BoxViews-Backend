package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Cada alta de producto nuevo consume un ID autoincremental de la BD.
 * No se recicla un código cuando una solicitud es rechazada.
 */
@Entity
@Table(name = "correlativos_rop")
public class CorrelativoRopEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    protected CorrelativoRopEntity() { }

    public static CorrelativoRopEntity nuevo() { return new CorrelativoRopEntity(); }
    public Long getId() { return id; }
}
