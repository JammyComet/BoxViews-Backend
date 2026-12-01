package cl.boxview.backend.controller;

import cl.boxview.backend.dto.CotizarSolicitudRequest;
import cl.boxview.backend.dto.CrearSolicitudRequest;
import cl.boxview.backend.dto.DecisionGerenciaRequest;
import cl.boxview.backend.modelo.SolicitudAbastecimiento;
import cl.boxview.backend.seguridad.ActorResolver;
import cl.boxview.backend.servicio.AbastecimientoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Etapa 5: HTTP para creación, cotización, decisión y consultas.
 * Acceso protegido por sesión autenticada y permisos de negocio.
 * No se ofrece borrado de solicitudes auditables.
 */
@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudController {
    private final AbastecimientoService servicio;
    private final ActorResolver actores;

    public SolicitudController(AbastecimientoService servicio, ActorResolver actores) {
        this.servicio = servicio;
        this.actores = actores;
    }

    @PostMapping
    public ResponseEntity<SolicitudAbastecimiento> crear(
            @RequestBody CrearSolicitudRequest datos, HttpServletRequest peticion) {
        SolicitudAbastecimiento creada = servicio.crear(datos, actores.obtener(peticion));
        return ResponseEntity.created(URI.create("/api/solicitudes/" + creada.id())).body(creada);
    }

    @GetMapping("/{id}")
    public SolicitudAbastecimiento consultar(@PathVariable Long id, HttpServletRequest peticion) {
        return servicio.consultar(id, actores.obtener(peticion));
    }

    @GetMapping
    public List<SolicitudAbastecimiento> listarSucursal(
            @RequestParam Long sucursalId, HttpServletRequest peticion) {
        return servicio.listarSucursal(sucursalId, actores.obtener(peticion));
    }

    @GetMapping("/gerencia/pendientes")
    public List<SolicitudAbastecimiento> pendientesGerencia(HttpServletRequest peticion) {
        return servicio.pendientesGerencia(actores.obtener(peticion));
    }

    @PutMapping("/{id}/cotizacion")
    public SolicitudAbastecimiento cotizar(@PathVariable Long id,
            @RequestBody CotizarSolicitudRequest datos, HttpServletRequest peticion) {
        return servicio.cotizar(id, datos, actores.obtener(peticion));
    }

    @PutMapping("/{id}/decision")
    public SolicitudAbastecimiento decidir(@PathVariable Long id,
            @RequestBody DecisionGerenciaRequest datos, HttpServletRequest peticion) {
        return servicio.decidir(id, datos, actores.obtener(peticion));
    }
}
