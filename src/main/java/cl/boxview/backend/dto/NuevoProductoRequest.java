package cl.boxview.backend.dto;

/** Datos para reservar la ficha de un producto nuevo; el código ROP lo asignará el servidor. */
public record NuevoProductoRequest(
        String nombre,
        String categoria,
        Integer minimo
) {}
