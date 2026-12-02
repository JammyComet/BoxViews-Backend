package cl.boxview.backend.controller;
import cl.boxview.backend.seguridad.ActorResolver;
import cl.boxview.backend.servicio.MinimoSucursalService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/sucursales/{sid}/minimos")
public class MinimoSucursalController {
    private final MinimoSucursalService servicio;private final ActorResolver actores;
    public MinimoSucursalController(MinimoSucursalService servicio,ActorResolver actores){this.servicio=servicio;this.actores=actores;}
    public record Cambio(Integer minimo){}
    @GetMapping public List<MinimoSucursalService.Minimo> listar(@PathVariable Long sid,HttpServletRequest r){return servicio.listar(sid,actores.obtener(r));}
    @PutMapping("/{pid}") @ResponseStatus(HttpStatus.NO_CONTENT) public void guardar(@PathVariable Long sid,@PathVariable Long pid,@RequestBody Cambio c,HttpServletRequest r){servicio.guardar(sid,pid,c.minimo(),actores.obtener(r));}
    @DeleteMapping("/{pid}") @ResponseStatus(HttpStatus.NO_CONTENT) public void restaurar(@PathVariable Long sid,@PathVariable Long pid,HttpServletRequest r){servicio.restaurar(sid,pid,actores.obtener(r));}
}
