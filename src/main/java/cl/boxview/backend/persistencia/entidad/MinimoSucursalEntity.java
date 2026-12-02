package cl.boxview.backend.persistencia.entidad;
import jakarta.persistence.*;
@Entity
@Table(name="minimos_sucursal", uniqueConstraints=@UniqueConstraint(columnNames={"sucursal_id","producto_id"}))
public class MinimoSucursalEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="sucursal_id",nullable=false) private Long sucursalId;
    @Column(name="producto_id",nullable=false) private Long productoId;
    @Column(nullable=false) private int minimo;
    protected MinimoSucursalEntity() {}
    public MinimoSucursalEntity(Long sid,Long pid,int minimo) {this.sucursalId=sid;this.productoId=pid;this.minimo=minimo;}
    public Long getProductoId(){return productoId;}
    public int getMinimo(){return minimo;}
    public void setMinimo(int valor){minimo=valor;}
}
