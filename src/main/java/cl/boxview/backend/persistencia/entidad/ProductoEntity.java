package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Ficha persistida del producto. Pendiente de catálogo no equivale a stock.
 * El código ROP es un identificador estable; QR es una vinculación distinta.
 */
@Entity
@Table(name = "productos", uniqueConstraints = {
        @UniqueConstraint(name = "uk_producto_codigo", columnNames = "codigo"),
        @UniqueConstraint(name = "uk_producto_qr", columnNames = "qr_vinculado")
}, indexes = {
        @Index(name = "idx_producto_pendiente", columnList = "pendiente_catalogo")
})
public class ProductoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(name = "codigo", nullable = false, length = 32)
    private String codigo;

    @NotBlank
    @Column(name = "nombre", nullable = false, length = 160)
    private String nombre;

    @NotBlank
    @Column(name = "categoria", nullable = false, length = 100)
    private String categoria;

    @Min(0)
    @Column(name = "minimo", nullable = false)
    private int minimo;

    @Column(name = "qr_vinculado", length = 255)
    private String qrVinculado;

    @Column(name = "pendiente_catalogo", nullable = false)
    private boolean pendienteCatalogo = true;

    /**
     * NULL is interpreted as active for records created before step 8.
     * Keep nullable during the local ddl-auto=update transition: existing MySQL rows
     * must remain visible and cannot silently default to inactive.
     */
    @Column(name = "activo")
    private Boolean activo = Boolean.TRUE;

    @NotNull
    @Column(name = "sucursal_registro_id", nullable = false)
    private Long sucursalRegistroId;

    protected ProductoEntity() { }

    public ProductoEntity(String codigo, String nombre, String categoria, int minimo,
                          Long sucursalRegistroId) {
        this.codigo = codigo;
        this.nombre = nombre;
        this.categoria = categoria;
        this.minimo = minimo;
        this.sucursalRegistroId = sucursalRegistroId;
        this.pendienteCatalogo = true;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getCategoria() { return categoria; }
    public int getMinimo() { return minimo; }
    public String getQrVinculado() { return qrVinculado; }
    public boolean isPendienteCatalogo() { return pendienteCatalogo; }
    public boolean isActivo() { return !Boolean.FALSE.equals(activo); }
    public Long getSucursalRegistroId() { return sucursalRegistroId; }

    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public void setMinimo(int minimo) { this.minimo = minimo; }
    public void setQrVinculado(String qrVinculado) { this.qrVinculado = qrVinculado; }
    public void setPendienteCatalogo(boolean pendienteCatalogo) { this.pendienteCatalogo = pendienteCatalogo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
