package cl.boxview.backend.dto;

import cl.boxview.backend.modelo.OrigenSolicitud;
import java.util.List;

/**
 * Datos recibidos por POST /api/solicitudes en el perfil local.
 * El ID del usuario y sus permisos NO se confiarán al cliente: se comprobarán
 * usando la identidad autenticada en el Service, cuando implementemos seguridad.
 */
public record CrearSolicitudRequest(
        Long sucursalId,
        Long bodegaId,
        OrigenSolicitud origen,
        String motivo,
        String proveedorCotizado,
        List<LineaSolicitudRequest> lineas
) {
    public CrearSolicitudRequest {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
    }
}
