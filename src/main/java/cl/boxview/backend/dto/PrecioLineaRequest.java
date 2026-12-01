package cl.boxview.backend.dto;

/** Precio cotizado en CLP para una línea persistida de solicitud de Bodega. */
public record PrecioLineaRequest(Long lineaId, Long precioUnitarioCotizado) { }
