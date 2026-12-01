package cl.boxview.backend.servicio;

/** La identidad resuelta no posee permiso para esta acción o sucursal. */
public class PermisoDenegadoException extends ReglaNegocioException {
    public PermisoDenegadoException(String mensaje) { super(mensaje); }
}
