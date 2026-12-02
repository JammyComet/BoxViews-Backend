package cl.boxview.backend.controller;

import cl.boxview.backend.dto.LoginRequest;
import cl.boxview.backend.dto.SesionResponse;
import cl.boxview.backend.dto.UsuarioActualResponse;
import cl.boxview.backend.seguridad.AutenticacionService;
import cl.boxview.backend.seguridad.UsuarioSesion;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AutenticacionController {
    private final AutenticacionService servicio;
    public AutenticacionController(AutenticacionService servicio) {this.servicio=servicio;}

    @PostMapping("/login")
    public SesionResponse entrar(@Valid @RequestBody LoginRequest datos) {
        return servicio.entrar(datos.correo(),datos.contrasena());
    }

    @GetMapping("/me")
    public UsuarioActualResponse perfil(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioSesion usuario) {
        return new UsuarioActualResponse(usuario.usuarioId(),usuario.correo(),usuario.rol(),usuario.sucursalId());
    }

    public record AltaEmpleado(String correo, String contrasena, cl.boxview.backend.servicio.RolOperativo rol) {}
    @PostMapping("/empleados")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrarEmpleado(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioSesion usuario, @RequestBody AltaEmpleado datos) {
        servicio.registrarEmpleado(usuario, datos.correo(), datos.contrasena(), datos.rol());
    }

    public record EstadoEmpleado(String correo, Boolean activo) {}
    @PutMapping("/empleados/estado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void estadoEmpleado(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioSesion usuario, @RequestBody EstadoEmpleado datos) {
        if (datos.activo() == null) throw new cl.boxview.backend.servicio.ReglaNegocioException("Indica el estado de la cuenta");
        servicio.estadoEmpleado(usuario, datos.correo(), datos.activo());
    }

    public record RestablecerEmpleado(String correo,String nueva) {}
    @PutMapping("/empleados/restablecer") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restablecerEmpleado(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioSesion usuario,@RequestBody RestablecerEmpleado datos) {
        servicio.restablecerEmpleado(usuario,datos.correo(),datos.nueva());
    }
    public record CambioClave(String actual, String nueva) {}
    @PutMapping("/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarClave(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioSesion usuario, @RequestBody CambioClave datos) {
        servicio.cambiarClave(usuario.usuarioId(), datos.actual(), datos.nueva());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void salir(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioSesion usuario,
                      @Parameter(hidden = true) @RequestHeader("Authorization") String encabezado) {
        servicio.cerrar(encabezado.substring(7).trim(),usuario.usuarioId());
    }
}
