package cl.boxview.backend.dto;

/** Includes lifecycle flags for editing; stock is available only in the inventory endpoint. */
public record ProductoDetalleResponse(Long id, String codigo, String nombre,
        String categoria, int minimo, String qrVinculado, Long sucursalRegistroId,
        boolean activo) { }
