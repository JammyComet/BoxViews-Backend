package cl.boxview.backend.dto;

/**
 * Debe indicarse productoId O nuevoProducto (no ambos).
 * Bodega envía precioUnitarioCotizado=null; Administración informa el precio.
 * Estas reglas se validarán en el Service, no en el Controller.
 */
public record LineaSolicitudRequest(
        Long productoId,
        NuevoProductoRequest nuevoProducto,
        Integer cantidad,
        Long precioUnitarioCotizado
) {}
