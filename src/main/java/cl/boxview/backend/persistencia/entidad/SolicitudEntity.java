package cl.boxview.backend.persistencia.entidad;

import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.modelo.OrigenSolicitud;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Solicitud persistida. Ambas entradas (Bodega/Admin) convergen en Gerencia. */
@Entity
@Table(name = "solicitudes_abastecimiento", indexes = {
        @Index(name = "idx_solicitud_sucursal", columnList = "sucursal_id"),
        @Index(name = "idx_solicitud_estado", columnList = "estado")
})
public class SolicitudEntity {
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @NotNull
    @Column(name = "bodega_id", nullable = false)
    private Long bodegaId;

    @NotNull
    @Column(name = "solicitante_id", nullable = false)
    private Long solicitanteId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "origen", nullable = false, length = 24)
    private OrigenSolicitud origen;

    @NotBlank
    @Column(name = "motivo", nullable = false, length = 1000)
    private String motivo;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 32)
    private EstadoSolicitud estado;

    @Column(name = "proveedor_cotizado", length = 160)
    private String proveedorCotizado;

    @Column(name = "observacion", length = 1000)
    private String observacion;

    @Column(name = "entrega_caja_id")
    private Long entregaCajaId;

    @Column(name = "creada_en", nullable = false, updatable = false)
    private Instant creadaEn;

    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LineaSolicitudEntity> lineas = new ArrayList<>();

    protected SolicitudEntity() { }

    public SolicitudEntity(Long sucursalId, Long bodegaId, Long solicitanteId,
                           OrigenSolicitud origen, String motivo, EstadoSolicitud estado) {
        this.sucursalId = sucursalId;
        this.bodegaId = bodegaId;
        this.solicitanteId = solicitanteId;
        this.origen = origen;
        this.motivo = motivo;
        this.estado = estado;
    }

    @PrePersist
    void registrarCreacion() {
        if (creadaEn == null) creadaEn = Instant.now();
    }

    public void agregarLinea(ProductoEntity producto, int cantidad, Long precioUnitarioCotizado) {
        lineas.add(new LineaSolicitudEntity(this, producto, cantidad, precioUnitarioCotizado));
    }

    public Long getId() { return id; }
    public Long getSucursalId() { return sucursalId; }
    public Long getBodegaId() { return bodegaId; }
    public Long getSolicitanteId() { return solicitanteId; }
    public OrigenSolicitud getOrigen() { return origen; }
    public String getMotivo() { return motivo; }
    public EstadoSolicitud getEstado() { return estado; }
    public String getProveedorCotizado() { return proveedorCotizado; }
    public String getObservacion() { return observacion; }
    public Long getEntregaCajaId() { return entregaCajaId; }
    public Instant getCreadaEn() { return creadaEn; }
    public List<LineaSolicitudEntity> getLineas() { return Collections.unmodifiableList(lineas); }

    public void setEstado(EstadoSolicitud estado) { this.estado = estado; }
    public void setProveedorCotizado(String proveedorCotizado) { this.proveedorCotizado = proveedorCotizado; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    public void setEntregaCajaId(Long entregaCajaId) { this.entregaCajaId = entregaCajaId; }
}
