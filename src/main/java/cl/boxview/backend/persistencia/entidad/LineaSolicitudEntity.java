package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;

/** Precios de compra enteros en CLP. Sin cotizar = null, nunca cero implícito. */
@Entity
@Table(name = "lineas_solicitud", indexes = {
        @Index(name = "idx_linea_solicitud", columnList = "solicitud_id")
})
public class LineaSolicitudEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitud_id", nullable = false)
    private SolicitudEntity solicitud;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private ProductoEntity producto;

    @Min(1)
    @Column(name = "cantidad", nullable = false)
    private int cantidad;

    @Min(0)
    @Column(name = "precio_unitario_cotizado")
    private Long precioUnitarioCotizado;

    protected LineaSolicitudEntity() { }

    LineaSolicitudEntity(SolicitudEntity solicitud, ProductoEntity producto, int cantidad,
                        Long precioUnitarioCotizado) {
        this.solicitud = solicitud;
        this.producto = producto;
        this.cantidad = cantidad;
        this.precioUnitarioCotizado = precioUnitarioCotizado;
    }

    public Long getId() { return id; }
    public SolicitudEntity getSolicitud() { return solicitud; }
    public ProductoEntity getProducto() { return producto; }
    public int getCantidad() { return cantidad; }
    public Long getPrecioUnitarioCotizado() { return precioUnitarioCotizado; }
    public void setPrecioUnitarioCotizado(Long precioUnitarioCotizado) {
        this.precioUnitarioCotizado = precioUnitarioCotizado;
    }
}
