package cl.boxview.backend.controller;

import cl.boxview.backend.servicio.PermisoDenegadoException;
import cl.boxview.backend.servicio.RecursoNoEncontradoException;
import cl.boxview.backend.servicio.ReglaNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

/** Errores JSON comprensibles para Retrofit, sin exponer detalles de SQL. */
@RestControllerAdvice
public class ApiErrorHandler {
    public record ErrorApi(String codigo, String mensaje, int estado, String ruta, Instant fecha) {}

    @ExceptionHandler(PermisoDenegadoException.class)
    public ResponseEntity<ErrorApi> permiso(PermisoDenegadoException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", ex.getMessage(), req);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorApi> inexistente(RecursoNoEncontradoException ex, HttpServletRequest req) {
        return error(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", ex.getMessage(), req);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorApi> regla(ReglaNegocioException ex, HttpServletRequest req) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "REGLA_NEGOCIO", ex.getMessage(), req);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorApi> concurrencia(OptimisticLockingFailureException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, "OPERACION_CONCURRENTE",
                "Los datos cambiaron durante la operación; consulta de nuevo y vuelve a intentarlo", req);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorApi> jsonInvalido(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return error(HttpStatus.BAD_REQUEST, "JSON_INVALIDO", "Revisa los datos y tipos del JSON enviado", req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorApi> conflicto(DataIntegrityViolationException ex, HttpServletRequest req) {
        return error(HttpStatus.CONFLICT, "CONFLICTO_DATOS", "La operación entra en conflicto con datos existentes", req);
    }

    private ResponseEntity<ErrorApi> error(HttpStatus status, String codigo, String mensaje,
                                           HttpServletRequest req) {
        return ResponseEntity.status(status).body(new ErrorApi(codigo, mensaje, status.value(),
                req.getRequestURI(), Instant.now()));
    }
}
