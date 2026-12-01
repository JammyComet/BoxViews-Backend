package cl.boxview.backend.dto;
import cl.boxview.backend.servicio.RolOperativo;
import java.time.Instant;
public record SesionResponse(String token, String tipo, Instant expiraEn,
                             Long usuarioId, String correo, RolOperativo rol, Long sucursalId) { }
