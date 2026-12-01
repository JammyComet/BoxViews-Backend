package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Existencia por producto, sucursal y ubicación física. */
@Entity
@Table(name = "existencias", uniqueConstraints = {
        @UniqueConstraint(name = "uk_existencia_ubicacion", columnNames = {
                "producto_id", "sucursal_id", "tipo_ubicacion", "ubicacion_id"
        })
}, indexes = {
        @Index(name = "idx_existencia_sucursal", columnList = "sucursal_id")
})
public class ExistenciaEntity {
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private ProductoEntity producto;

    @NotNull
    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_ubicacion", nullable = false, length = 16)
    private TipoUbicacion tipoUbicacion;

    @NotNull
    @Column(name = "ubicacion_id", nullable = false)
    private Long ubicacionId;

    @Min(0)
    @Column(name = "cantidad", nullable = false)
    private int cantidad;

    protected ExistenciaEntity() { }

    public ExistenciaEntity(ProductoEntity producto, Long sucursalId,
                            TipoUbicacion tipoUbicacion, Long ubicacionId, int cantidad) {
        this.producto = producto;
        this.sucursalId = sucursalId;
        this.tipoUbicacion = tipoUbicacion;
        this.ubicacionId = ubicacionId;
        this.cantidad = cantidad;
    }

    public Long getId() { return id; }
    public ProductoEntity getProducto() { return producto; }
    public Long getSucursalId() { return sucursalId; }
    public TipoUbicacion getTipoUbicacion() { return tipoUbicacion; }
    public Long getUbicacionId() { return ubicacionId; }
    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }
}
