package cl.boxview.backend.dto;

import cl.boxview.backend.persistencia.entidad.TipoUbicacion;

public record ExistenciaResponse(Long productoId, String codigoProducto, Long sucursalId,
        TipoUbicacion tipoUbicacion, Long ubicacionId, int cantidad) { }
