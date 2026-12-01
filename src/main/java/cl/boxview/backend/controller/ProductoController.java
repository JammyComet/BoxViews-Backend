package cl.boxview.backend.controller;

import cl.boxview.backend.dto.EditarProductoRequest;
import cl.boxview.backend.dto.ProductoDetalleResponse;
import cl.boxview.backend.seguridad.ActorResolver;
import cl.boxview.backend.servicio.ProductoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Catalog reads and controlled edits. New products are created through /api/solicitudes. */
@RestController
@RequestMapping("/api/productos")
public class ProductoController {
    private final ProductoService servicio;
    private final ActorResolver actores;

    public ProductoController(ProductoService servicio, ActorResolver actores) {
        this.servicio = servicio;
        this.actores = actores;
    }

    @GetMapping
    public List<ProductoDetalleResponse> listar(
            @RequestParam(defaultValue = "false") boolean incluirInactivos,
            HttpServletRequest peticion) {
        return servicio.listar(incluirInactivos, actores.obtener(peticion));
    }

    @GetMapping("/buscar")
    public ProductoDetalleResponse buscar(@RequestParam(required = false) String codigo,
            @RequestParam(required = false) String qr, HttpServletRequest peticion) {
        return servicio.buscar(codigo, qr, actores.obtener(peticion));
    }

    @GetMapping("/{id}")
    public ProductoDetalleResponse consultar(@PathVariable Long id, HttpServletRequest peticion) {
        return servicio.consultar(id, actores.obtener(peticion));
    }

    @PutMapping("/{id}")
    public ProductoDetalleResponse editar(@PathVariable Long id,
            @RequestBody EditarProductoRequest datos, HttpServletRequest peticion) {
        return servicio.editar(id, datos, actores.obtener(peticion));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Long id, HttpServletRequest peticion) {
        servicio.desactivar(id, actores.obtener(peticion));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/reactivar")
    public ProductoDetalleResponse reactivar(@PathVariable Long id, HttpServletRequest peticion) {
        return servicio.reactivar(id, actores.obtener(peticion));
    }
}
