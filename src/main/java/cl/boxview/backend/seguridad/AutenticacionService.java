package cl.boxview.backend.seguridad;

import cl.boxview.backend.dto.SesionResponse;
import cl.boxview.backend.persistencia.entidad.SesionEntity;
import cl.boxview.backend.persistencia.entidad.UsuarioEntity;
import cl.boxview.backend.persistencia.repositorio.SesionRepository;
import cl.boxview.backend.persistencia.repositorio.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/** Sesiones opacas de 256 bits, expiración de 8 horas y revocación real en DB. */
@Service
public class AutenticacionService {
    private static final SecureRandom ALEATORIO=new SecureRandom();
    private final UsuarioRepository usuarios;
    private final SesionRepository sesiones;
    private final PasswordEncoder encoder;
    public AutenticacionService(UsuarioRepository usuarios,SesionRepository sesiones,PasswordEncoder encoder) {
        this.usuarios=usuarios; this.sesiones=sesiones; this.encoder=encoder;
    }

    @Transactional
    public SesionResponse entrar(String correo, String contrasena) {
        if (correo==null || contrasena==null) throw credencialesIncorrectas();
        UsuarioEntity usuario=usuarios.findByCorreoIgnoreCase(correo.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(this::credencialesIncorrectas);
        if (!usuario.isActivo() || !encoder.matches(contrasena,usuario.getClaveHash())) {
            throw credencialesIncorrectas();
        }
        byte[] bytes=new byte[32]; ALEATORIO.nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expira=Instant.now().plus(8,ChronoUnit.HOURS);
        sesiones.save(new SesionEntity(usuario.getId(),resumenToken(token),expira));
        return new SesionResponse(token,"Bearer",expira,usuario.getId(),
                usuario.getCorreo(),usuario.getRol(),usuario.getSucursalId());
    }

    @Transactional(readOnly=true)
    public Optional<UsuarioSesion> verificar(String token) {
        if (token==null || token.length()>512 || token.isBlank()) return Optional.empty();
        return sesiones.findByTokenHash(resumenToken(token))
                .filter(s -> !s.isRevocada() && s.getVenceEn().isAfter(Instant.now()))
                .flatMap(s -> usuarios.findById(s.getUsuarioId()))
                .filter(UsuarioEntity::isActivo)
                .map(u -> new UsuarioSesion(u.getId(),u.getCorreo(),u.getRol(),u.getSucursalId()));
    }

    @Transactional
    public void cerrar(String token, Long usuarioId) {
        if (token==null || token.length()>512) return;
        sesiones.findByTokenHash(resumenToken(token))
                .filter(s -> s.getUsuarioId().equals(usuarioId))
                .ifPresent(SesionEntity::revocar);
    }

    private ResponseStatusException credencialesIncorrectas() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Correo o contraseña incorrectos");
    }

    private static String resumenToken(String token) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch(NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible",e);
        }
    }
}
