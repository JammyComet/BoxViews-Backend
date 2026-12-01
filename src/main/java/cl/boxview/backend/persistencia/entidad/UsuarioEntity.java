package cl.boxview.backend.persistencia.entidad;

import cl.boxview.backend.servicio.RolOperativo;
import jakarta.persistence.*;

@Entity
@Table(name="usuarios", uniqueConstraints=@UniqueConstraint(name="uk_usuario_correo",columnNames="correo"))
public class UsuarioEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=180) private String correo;
    @Column(name="clave_hash",nullable=false,length=100) private String claveHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=40) private RolOperativo rol;
    @Column(name="sucursal_id") private Long sucursalId;
    @Column(nullable=false) private boolean activo=true;

    protected UsuarioEntity() { }
    public UsuarioEntity(String correo, String claveHash, RolOperativo rol, Long sucursalId) {
        this.correo=correo.toLowerCase(java.util.Locale.ROOT).trim();
        this.claveHash=claveHash; this.rol=rol; this.sucursalId=sucursalId;
    }
    public Long getId() {return id;}
    public String getCorreo() {return correo;}
    public String getClaveHash() {return claveHash;}
    public RolOperativo getRol() {return rol;}
    public Long getSucursalId() {return sucursalId;}
    public boolean isActivo() {return activo;}
    public void setClaveHash(String hash) {this.claveHash=hash;}
    public void setActivo(boolean activo) {this.activo=activo;}
}
