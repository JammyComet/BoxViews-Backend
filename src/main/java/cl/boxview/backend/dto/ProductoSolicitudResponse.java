package cl.boxview.backend.dto;
public record ProductoSolicitudResponse(Long id, String codigo, String nombre, String categoria, int minimo, String qrVinculado, boolean pendienteCatalogo) { }
