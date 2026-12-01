package cl.boxview.backend.controller;

import cl.boxview.backend.dto.*;
import cl.boxview.backend.seguridad.ActorResolver;
import cl.boxview.backend.servicio.RecepcionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

/** APIs de demostración local: no usar cabeceras X-Demo en producción. */
@RestController
@Profile("local")
@RequestMapping("/api/solicitudes")
public class RecepcionController {
    private final RecepcionService servicio;
    private final ActorResolver actores;

    public RecepcionController(RecepcionService servicio, ActorResolver actores) {
        this.servicio = servicio;
        this.actores = actores;
    }

    @PutMapping("/{id}/programacion")
    public EntregaEstadoResponse programar(@PathVariable Long id,
            @RequestBody ProgramarEntregaRequest datos, HttpServletRequest peticion) {
        return servicio.programar(id, datos, actores.obtener(peticion));
    }

    @PostMapping("/{id}/llegada")
    public RecepcionResumen registrarLlegada(@PathVariable Long id,
            @RequestBody RegistrarLlegadaRequest datos, HttpServletRequest peticion) {
        return servicio.registrarLlegada(id, datos, actores.obtener(peticion));
    }

    @PutMapping("/{id}/productos/{productoId}/qr")
    public ProductoCatalogoResponse vincularQr(@PathVariable Long id, @PathVariable Long productoId,
            @RequestBody VincularQrRequest datos, HttpServletRequest peticion) {
        return servicio.vincularQr(id, productoId, datos, actores.obtener(peticion));
    }

    @PostMapping("/{id}/recepcion")
    public RecepcionResumen confirmar(@PathVariable Long id,
            @RequestBody ConfirmarRecepcionRequest datos, HttpServletRequest peticion) {
        return servicio.confirmar(id, datos, actores.obtener(peticion));
    }

    @GetMapping("/{id}/recepcion")
    public RecepcionResumen consultar(@PathVariable Long id, HttpServletRequest peticion) {
        return servicio.consultarRecepcion(id, actores.obtener(peticion));
    }
}
