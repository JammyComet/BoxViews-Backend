package cl.boxview.backend.dto;

import java.util.List;

public record ConfirmarRecepcionRequest(List<LineaRecepcionRequest> lineas, String observacion) { }
