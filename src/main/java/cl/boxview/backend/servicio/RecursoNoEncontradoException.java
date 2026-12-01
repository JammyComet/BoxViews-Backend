package cl.boxview.backend.servicio;

/** Entidad solicitada no encontrada. */
public class RecursoNoEncontradoException extends ReglaNegocioException {
    public RecursoNoEncontradoException(String mensaje) { super(mensaje); }
}
