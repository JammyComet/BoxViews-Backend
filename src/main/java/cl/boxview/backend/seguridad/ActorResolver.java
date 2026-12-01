package cl.boxview.backend.seguridad;

import cl.boxview.backend.servicio.ActorAutorizado;
import jakarta.servlet.http.HttpServletRequest;

/** Abstracción para obtener el actor verificado; luego se implementará con Spring Security. */
public interface ActorResolver {
    ActorAutorizado obtener(HttpServletRequest request);
}
