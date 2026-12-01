package cl.boxview.backend.dto;

/** Sin stock incluido: cada sucursal y ubicación tienen su propio saldo. */
public record ProductoCatalogoResponse(Long id, String codigo, String nombre,
        String categoria, int minimo, String qrVinculado) { }
