package cl.boxview.backend.servicio;

/**
 * Contexto confiable de un usuario ya autenticado. NO construir desde JSON que envíe Android.
 * La capa de autenticación/roles (pendiente) será quien lo suministre al Service.
 */
public record ActorAutorizado(Long usuarioId, Long sucursalId, RolOperativo rol) {
    public ActorAutorizado {
        if (usuarioId == null || usuarioId <= 0 || rol == null) {
            throw new IllegalArgumentException("Actor sin identidad o rol válidos");
        }
        if (rol != RolOperativo.GERENCIA && (sucursalId == null || sucursalId <= 0)) {
            throw new IllegalArgumentException("El usuario de sucursal requiere una sucursal autorizada");
        }
    }
}
