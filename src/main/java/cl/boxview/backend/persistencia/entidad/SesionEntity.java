package cl.boxview.backend.persistencia.entidad;

import jakarta.persistence.*;
import java.time.Instant;

/** Solo se guarda SHA-256 del token, nunca el token recuperable. */
@Entity
@Table(name="sesiones", uniqueConstraints=@UniqueConstraint(name="uk_sesion_hash",columnNames="token_hash"),
        indexes={@Index(name="idx_sesion_usuario",columnList="usuario_id")})
public class SesionEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="usuario_id",nullable=false) private Long usuarioId;
    @Column(name="token_hash",nullable=false,length=64) private String tokenHash;
    @Column(name="vence_en",nullable=false) private Instant venceEn;
    @Column(nullable=false) private boolean revocada=false;

    protected SesionEntity() { }
    public SesionEntity(Long usuarioId,String tokenHash,Instant venceEn) {
        this.usuarioId=usuarioId; this.tokenHash=tokenHash; this.venceEn=venceEn;
    }
    public Long getUsuarioId(){return usuarioId;}
    public String getTokenHash(){return tokenHash;}
    public Instant getVenceEn(){return venceEn;}
    public boolean isRevocada(){return revocada;}
    public void revocar(){this.revocada=true;}
}
