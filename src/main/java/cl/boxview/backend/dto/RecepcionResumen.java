package cl.boxview.backend.dto;

import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.persistencia.entidad.EstadoRecepcion;
import java.time.Instant;
import java.util.List;

public record RecepcionResumen(Long id, Long solicitudId, EstadoRecepcion etapa,
        EstadoSolicitud estadoSolicitud, Long operadorLlegadaId, Long confirmadorId,
        Instant fechaLlegada, Instant fechaConfirmacion, String observacion,
        List<LineaConfirmada> lineas) {
    public record LineaConfirmada(Long lineaId, Long productoId, int cantidadRecibida) { }
}
