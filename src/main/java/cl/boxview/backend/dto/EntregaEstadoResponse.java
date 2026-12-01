package cl.boxview.backend.dto;

import cl.boxview.backend.modelo.EstadoSolicitud;

public record EntregaEstadoResponse(Long solicitudId, EstadoSolicitud estado, Long entregaCajaId) { }
