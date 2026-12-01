package cl.boxview.backend.seguridad;

import cl.boxview.backend.servicio.ActorAutorizado;
import cl.boxview.backend.servicio.RolOperativo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * SOLO pruebas de desarrollo en el propio PC.
 * Los encabezados X-Demo-* NO acreditan identidad: nunca desplegar el perfil local.
 * Las peticiones desde otras direcciones se bloquean (no se aceptan cabeceras de proxy).
 */
@Component
@Profile("local")
public class ActorLocalDemoResolver implements ActorResolver {
    @Override
    public ActorAutorizado obtener(HttpServletRequest request) {
        try {
            String direccion = request.getRemoteAddr();
            if (direccion == null || !InetAddress.getByName(direccion).isLoopbackAddress()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "La API de demostración solo permite solicitudes desde este equipo");
            }
        } catch (UnknownHostException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No se pudo comprobar el origen de la solicitud");
        }
        try {
            String valorUsuario = request.getHeader("X-Demo-Usuario");
            String valorRol = request.getHeader("X-Demo-Rol");
            String valorSucursal = request.getHeader("X-Demo-Sucursal");
            Long usuario = Long.valueOf(valorUsuario);
            RolOperativo rol = RolOperativo.valueOf(valorRol);
            Long sucursal = valorSucursal == null || valorSucursal.isBlank()
                    ? null : Long.valueOf(valorSucursal);
            return new ActorAutorizado(usuario, sucursal, rol);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Encabezados de DEMO inválidos: X-Demo-Usuario, X-Demo-Rol y X-Demo-Sucursal (si corresponde)");
        }
    }
}
