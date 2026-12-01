package cl.boxview.backend.dto;

/** Decisión de Gerencia; el rechazo requiere una justificación. */
public record DecisionGerenciaRequest(Decision decision, String observacion) {
    public enum Decision { APROBAR, RECHAZAR }
}
