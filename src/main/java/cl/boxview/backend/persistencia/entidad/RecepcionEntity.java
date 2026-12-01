package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Registro auditable de una recepción; una única recepción final por solicitud. */
@Entity
@Table(name = "recepciones", uniqueConstraints =
        @UniqueConstraint(name = "uk_recepcion_solicitud", columnNames = "solicitud_id"))
public class RecepcionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitud_id", nullable = false, unique = true)
    private SolicitudEntity solicitud;

    @Column(name = "operador_llegada_id", nullable = false)
    private Long operadorLlegadaId;

    @Column(name = "fecha_llegada", nullable = false)
    private Instant fechaLlegada;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 28)
    private EstadoRecepcion estado;

    @Column(name = "confirmador_id")
    private Long confirmadorId;

    @Column(name = "fecha_confirmacion")
    private Instant fechaConfirmacion;

    @Column(name = "observacion", length = 500)
    private String observacion;

    @OneToMany(mappedBy = "recepcion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RecepcionLineaEntity> lineas = new ArrayList<>();

    protected RecepcionEntity() { }

    public RecepcionEntity(SolicitudEntity solicitud, Long operadorLlegadaId, String observacion) {
        this.solicitud = solicitud;
        this.operadorLlegadaId = operadorLlegadaId;
        this.observacion = observacion;
        this.estado = EstadoRecepcion.LLEGADA_REGISTRADA;
        this.fechaLlegada = Instant.now();
    }

    public void confirmar(Long confirmadorId, String observacion) {
        this.confirmadorId = confirmadorId;
        this.observacion = observacion;
        this.estado = EstadoRecepcion.CONFIRMADA;
        this.fechaConfirmacion = Instant.now();
    }

    public void registrarLinea(LineaSolicitudEntity linea, int cantidad) {
        this.lineas.add(new RecepcionLineaEntity(this, linea, cantidad));
    }

    public Long getId() { return id; }
    public SolicitudEntity getSolicitud() { return solicitud; }
    public Long getOperadorLlegadaId() { return operadorLlegadaId; }
    public Instant getFechaLlegada() { return fechaLlegada; }
    public EstadoRecepcion getEstado() { return estado; }
    public Long getConfirmadorId() { return confirmadorId; }
    public Instant getFechaConfirmacion() { return fechaConfirmacion; }
    public String getObservacion() { return observacion; }
    public List<RecepcionLineaEntity> getLineas() { return Collections.unmodifiableList(lineas); }
}
