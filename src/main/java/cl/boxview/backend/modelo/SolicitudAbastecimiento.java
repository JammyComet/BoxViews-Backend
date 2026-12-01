package cl.boxview.backend.modelo;

import java.util.List;

/**
 * Solicitud común a Bodega y Administración; ambas convergen en Gerencia.
 * Los identificadores de sucursal/bodega evitan mezclar ubicaciones.
 * Modelo de dominio desacoplado de las entidades JPA y de la base de datos.
 */
public record SolicitudAbastecimiento(
        Long id,
        Long sucursalId,
        Long bodegaId,
        Long solicitanteId,
        OrigenSolicitud origen,
        String motivo,
        EstadoSolicitud estado,
        String proveedorCotizado,
        String observacion,
        Long entregaCajaId,
        List<LineaSolicitud> lineas
) {
    public SolicitudAbastecimiento {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
    }
}
