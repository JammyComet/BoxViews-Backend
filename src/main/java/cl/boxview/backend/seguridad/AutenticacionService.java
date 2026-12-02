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
        if (correo==null || contrasena==null || contrasena.getBytes(StandardCharsets.UTF_8).length > 72) throw credencialesIncorrectas();
        UsuarioEntity usuario=usuarios.bloquearPorCorreo(correo.trim().toLowerCase(Locale.ROOT))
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

    @Transactional
    public void cambiarClave(Long id, String actual, String nueva) {
        if (actual == null || nueva == null || actual.getBytes(StandardCharsets.UTF_8).length > 72 || nueva.length() < 8 ||
                nueva.getBytes(StandardCharsets.UTF_8).length > 72 || nueva.equals(actual))
            throw new cl.boxview.backend.servicio.ReglaNegocioException("La contraseña nueva debe ser diferente y tener al menos 8 caracteres (máximo 72 bytes)");
        UsuarioEntity u = usuarios.bloquearPorId(id).orElseThrow(this::credencialesIncorrectas);
        if (!u.isActivo() || !encoder.matches(actual,u.getClaveHash()))
            throw new cl.boxview.backend.servicio.ReglaNegocioException("La contraseña actual no es correcta");
        u.setClaveHash(encoder.encode(nueva));
        usuarios.saveAndFlush(u);
        sesiones.revocarTodas(id);
    }

    /** Alta de credenciales; la sucursal se obtiene del token, nunca del cuerpo HTTP. */
    @Transactional
    public void registrarEmpleado(UsuarioSesion actor, String correo, String clave,
                                 cl.boxview.backend.servicio.RolOperativo rol) {
        if (actor == null || actor.rol() != cl.boxview.backend.servicio.RolOperativo.ADMIN_SUCURSAL || actor.sucursalId() == null)
            throw new cl.boxview.backend.servicio.PermisoDenegadoException("Solo Administración puede registrar empleados");
        if (rol == null || !java.util.Set.of(cl.boxview.backend.servicio.RolOperativo.JEFE_BODEGA,
                cl.boxview.backend.servicio.RolOperativo.OPERADOR_BODEGA,
                cl.boxview.backend.servicio.RolOperativo.JEFE_TIENDA,
                cl.boxview.backend.servicio.RolOperativo.TRABAJADOR_TIENDA).contains(rol))
            throw new cl.boxview.backend.servicio.ReglaNegocioException("Rol no permitido para empleados");
        String mail = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        if (mail.length() > 180 || !mail.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$") ||
                clave == null || clave.length() < 8 || clave.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new cl.boxview.backend.servicio.ReglaNegocioException("Correo o contraseña inicial no válidos");
        var anterior = usuarios.findByCorreoIgnoreCase(mail);
        if (anterior.isPresent()) {
            // Reintento tras pérdida de respuesta: no modificar ninguna cuenta existente.
            var u = anterior.get();
            if (u.isActivo() && u.getRol() == rol && java.util.Objects.equals(u.getSucursalId(), actor.sucursalId())
                    && encoder.matches(clave,u.getClaveHash())) return;
            throw new cl.boxview.backend.servicio.ReglaNegocioException("El correo ya está registrado");
        }
        usuarios.saveAndFlush(new UsuarioEntity(mail,encoder.encode(clave),rol,actor.sucursalId()));
    }

    @Transactional
    public void estadoEmpleado(UsuarioSesion actor, String correo, boolean activo) {
        if (actor == null || actor.rol() != cl.boxview.backend.servicio.RolOperativo.ADMIN_SUCURSAL || actor.sucursalId() == null)
            throw new cl.boxview.backend.servicio.PermisoDenegadoException("Solo Administración puede cambiar el estado");
        var u = usuarios.bloquearPorCorreo(correo == null ? "" : correo.trim())
            .orElseThrow(() -> new cl.boxview.backend.servicio.RecursoNoEncontradoException("La cuenta no existe en el servidor"));
        if (!java.util.Objects.equals(actor.sucursalId(), u.getSucursalId()) ||
                u.getRol() == cl.boxview.backend.servicio.RolOperativo.ADMIN_SUCURSAL ||
                u.getRol() == cl.boxview.backend.servicio.RolOperativo.GERENCIA)
            throw new cl.boxview.backend.servicio.PermisoDenegadoException("No administras esa cuenta");
        u.setActivo(activo);
        usuarios.saveAndFlush(u);
        if (!activo) sesiones.revocarTodas(u.getId());
    }

    @Transactional
    public void restablecerEmpleado(UsuarioSesion actor,String correo,String nueva) {
        if (actor == null || actor.rol() != cl.boxview.backend.servicio.RolOperativo.ADMIN_SUCURSAL || actor.sucursalId() == null)
            throw new cl.boxview.backend.servicio.PermisoDenegadoException("Solo Administración puede restablecer una cuenta");
        if (nueva == null || nueva.length() < 8 || nueva.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new cl.boxview.backend.servicio.ReglaNegocioException("Contraseña inválida (8 caracteres a 72 bytes)");
        var u=usuarios.bloquearPorCorreo(correo==null?"":correo.trim()).orElseThrow(()->new cl.boxview.backend.servicio.RecursoNoEncontradoException("Cuenta no encontrada"));
        if (!java.util.Objects.equals(actor.sucursalId(),u.getSucursalId()) || u.getRol()==cl.boxview.backend.servicio.RolOperativo.ADMIN_SUCURSAL || u.getRol()==cl.boxview.backend.servicio.RolOperativo.GERENCIA)
            throw new cl.boxview.backend.servicio.PermisoDenegadoException("No administras esta cuenta");
        if (!u.isActivo()) throw new cl.boxview.backend.servicio.ReglaNegocioException("La cuenta está desactivada");
        u.setClaveHash(encoder.encode(nueva));usuarios.saveAndFlush(u);sesiones.revocarTodas(u.getId());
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
