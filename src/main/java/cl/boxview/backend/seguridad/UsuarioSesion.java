package cl.boxview.backend.seguridad;
import cl.boxview.backend.servicio.RolOperativo;
/** Identidad verificada desde una sesión persistida, no desde headers de rol. */
public record UsuarioSesion(Long usuarioId, String correo, RolOperativo rol, Long sucursalId) { }
