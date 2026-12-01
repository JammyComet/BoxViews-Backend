package cl.boxview.backend.seguridad;
import cl.boxview.backend.servicio.ActorAutorizado;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.security.authentication.InsufficientAuthenticationException;

@Component
public class ActorSesionResolver implements ActorResolver {
    @Override
    public ActorAutorizado obtener(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioSesion sesion) || !auth.isAuthenticated()) {
            throw new InsufficientAuthenticationException("Debes iniciar sesión");
        }
        return new ActorAutorizado(sesion.usuarioId(),sesion.sucursalId(),sesion.rol());
    }
}
