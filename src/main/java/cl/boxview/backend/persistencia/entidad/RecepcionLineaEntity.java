package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.*;

/** Cantidades verdaderamente recibidas, no las solicitadas. */
@Entity
@Table(name = "recepciones_lineas", uniqueConstraints =
    @UniqueConstraint(name = "uk_recepcion_linea", columnNames = {"recepcion_id", "linea_solicitud_id"}))
public class RecepcionLineaEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recepcion_id", nullable = false)
    private RecepcionEntity recepcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "linea_solicitud_id", nullable = false)
    private LineaSolicitudEntity lineaSolicitud;

    @Column(name = "cantidad_recibida", nullable = false)
    private int cantidadRecibida;

    protected RecepcionLineaEntity() { }

    RecepcionLineaEntity(RecepcionEntity recepcion, LineaSolicitudEntity lineaSolicitud, int cantidad) {
        this.recepcion = recepcion;
        this.lineaSolicitud = lineaSolicitud;
        this.cantidadRecibida = cantidad;
    }

    public Long getId() { return id; }
    public LineaSolicitudEntity getLineaSolicitud() { return lineaSolicitud; }
    public int getCantidadRecibida() { return cantidadRecibida; }
}
