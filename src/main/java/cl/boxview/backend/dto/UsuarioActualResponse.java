package cl.boxview.backend.dto;
import cl.boxview.backend.servicio.RolOperativo;
public record UsuarioActualResponse(Long usuarioId, String correo, RolOperativo rol, Long sucursalId) { }
