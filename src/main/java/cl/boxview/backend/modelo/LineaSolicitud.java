package cl.boxview.backend.modelo;

/** Línea de abastecimiento: el precio unitario es nulo antes de la cotización. */
public record LineaSolicitud(
        Long id,
        Long solicitudId,
        Long productoId,
        int cantidad,
        Long precioUnitarioCotizado
) {}
