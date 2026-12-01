package cl.boxview.backend.controller;

import cl.boxview.backend.dto.ExistenciaResponse;
import cl.boxview.backend.dto.ProductoCatalogoResponse;
import cl.boxview.backend.seguridad.ActorResolver;
import cl.boxview.backend.servicio.RecepcionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Solo lectura en esta etapa; stock se modifica por recepción confirmada. */
@RestController
@Profile("local")
public class InventarioController {
    private final RecepcionService servicio;
    private final ActorResolver actores;

    public InventarioController(RecepcionService servicio, ActorResolver actores) {
        this.servicio = servicio;
        this.actores = actores;
    }

    @GetMapping("/api/catalogo")
    public List<ProductoCatalogoResponse> catalogo(HttpServletRequest req) {
        return servicio.catalogo(actores.obtener(req));
    }

    @GetMapping("/api/sucursales/{sucursalId}/existencias")
    public List<ExistenciaResponse> existencias(@PathVariable Long sucursalId, HttpServletRequest req) {
        return servicio.existenciasSucursal(sucursalId, actores.obtener(req));
    }
}
