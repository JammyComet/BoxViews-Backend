package cl.boxview.backend.dto;

import java.util.List;

/** Administración cotiza todas las líneas de una solicitud enviada por Bodega. */
public record CotizarSolicitudRequest(String proveedorCotizado, List<PrecioLineaRequest> precios) {
    public CotizarSolicitudRequest {
        precios = precios == null ? List.of() : List.copyOf(precios);
    }
}
