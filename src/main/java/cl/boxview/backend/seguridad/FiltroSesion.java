package cl.boxview.backend.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

/** Valida el token Bearer opaco en MySQL; no confía en cabeceras de identidad. */
public class FiltroSesion extends OncePerRequestFilter {
    private final AutenticacionService servicio;
    public FiltroSesion(AutenticacionService servicio) {this.servicio=servicio;}

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String encabezado=request.getHeader("Authorization");
        if (encabezado!=null && encabezado.startsWith("Bearer ")) {
            String token=encabezado.substring(7).trim();
            servicio.verificar(token).ifPresent(usuario -> {
                var permisos=List.of(new SimpleGrantedAuthority("ROLE_"+usuario.rol().name()));
                var auth=new UsernamePasswordAuthenticationToken(usuario,null,permisos);
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }
        try {
            chain.doFilter(request,response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
