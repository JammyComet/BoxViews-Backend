package cl.boxview.backend.servicio;

/** Incumplimiento de una regla del proceso de abastecimiento. */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) { super(mensaje); }
}
