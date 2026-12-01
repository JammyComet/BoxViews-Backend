package cl.boxview.backend.servicio;

import cl.boxview.backend.dto.EditarProductoRequest;
import cl.boxview.backend.dto.ProductoDetalleResponse;
import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Catalog administration. New records are created ONLY by the abastecimiento workflow.
 * Deactivating never deletes history, changes stock, or alters the reserved ROP/QR.
 */
@Service
public class ProductoService {
    private final ProductoRepository productos;

    public ProductoService(ProductoRepository productos) {
        this.productos = productos;
    }

    /** The normal catalog remains shared across branches, without inactive or pending rows. */
    @Transactional(readOnly = true)
    public List<ProductoDetalleResponse> listar(boolean incluirInactivos, ActorAutorizado actor) {
        exigirActor(actor);
        if (!incluirInactivos) {
            return productos.findByPendienteCatalogoFalseOrderByNombreAsc().stream()
                    .map(ProductoService::convertir).toList();
        }
        exigirAdministrador(actor);
        List<ProductoEntity> lista = actor.rol() == RolOperativo.GERENCIA
                ? productos.listarCatalogoConInactivos()
                : productos.findByPendienteCatalogoFalseAndSucursalRegistroIdOrderByNombreAsc(actor.sucursalId());
        return lista.stream().map(ProductoService::convertir).toList();
    }

    @Transactional(readOnly = true)
    public ProductoDetalleResponse consultar(Long id, ActorAutorizado actor) {
        exigirActor(actor);
        return convertir(visiblePara(actor, obtener(id)));
    }

    @Transactional(readOnly = true)
    public ProductoDetalleResponse buscar(String codigo, String qr, ActorAutorizado actor) {
        exigirActor(actor);
        boolean buscaCodigo = codigo != null && !codigo.isBlank();
        boolean buscaQr = qr != null && !qr.isBlank();
        exigir(buscaCodigo != buscaQr, "Indica un código ROP o un QR (solo uno)");
        ProductoEntity p;
        if (buscaCodigo) {
            String limpio = codigo.strip().toUpperCase(Locale.ROOT);
            exigir(limpio.length() <= 32, "Código ROP demasiado largo");
            p = productos.findByCodigo(limpio)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
        } else {
            String limpio = qr.strip();
            exigir(limpio.length() <= 255, "QR demasiado largo");
            p = productos.findByQrVinculado(limpio)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
        }
        return convertir(visiblePara(actor, p));
    }

    @Transactional
    public ProductoDetalleResponse editar(Long id, EditarProductoRequest datos, ActorAutorizado actor) {
        exigirAdministrador(actor);
        ProductoEntity p = obtener(id);
        exigirSucursalAdministrada(actor, p);
        exigirCatalogado(p);
        exigir(p.isActivo(), "Reactiva el producto antes de editarlo");
        exigir(datos != null, "Indica los datos para editar el producto");
        String nombre = texto(datos.nombre(), "nombre", 3, 160);
        String categoria = texto(datos.categoria(), "categoría", 2, 100);
        exigir(datos.minimo() != null && datos.minimo() >= 0 && datos.minimo() <= 100_000,
                "Stock mínimo fuera de rango");
        exigir(!productos.existsBySucursalRegistroIdAndNombreIgnoreCaseAndIdNot(
                        p.getSucursalRegistroId(), nombre, p.getId()),
                "Ya existe otro producto con ese nombre en esta sucursal");
        p.setNombre(nombre);
        p.setCategoria(categoria);
        p.setMinimo(datos.minimo());
        return convertir(productos.saveAndFlush(p));
    }

    /** DELETE is a soft delete. Existing balances, orders and audit rows remain untouched. */
    @Transactional
    public void desactivar(Long id, ActorAutorizado actor) {
        exigirAdministrador(actor);
        ProductoEntity p = obtener(id);
        exigirSucursalAdministrada(actor, p);
        exigirCatalogado(p);
        exigir(p.isActivo(), "El producto ya está desactivado");
        p.setActivo(false);
        productos.saveAndFlush(p);
    }

    @Transactional
    public ProductoDetalleResponse reactivar(Long id, ActorAutorizado actor) {
        exigirAdministrador(actor);
        ProductoEntity p = obtener(id);
        exigirSucursalAdministrada(actor, p);
        exigirCatalogado(p);
        exigir(!p.isActivo(), "El producto ya está activo");
        p.setActivo(true);
        return convertir(productos.saveAndFlush(p));
    }

    private ProductoEntity obtener(Long id) {
        exigir(id != null && id > 0, "Identificador de producto inválido");
        return productos.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
    }

    private ProductoEntity visiblePara(ActorAutorizado actor, ProductoEntity p) {
        // Pending codes are intentionally not accessible through the general catalog.
        if (p.isPendienteCatalogo()) throw new RecursoNoEncontradoException("Producto no encontrado");
        if (!p.isActivo()) {
            if (actor.rol() != RolOperativo.GERENCIA
                    && !(actor.rol() == RolOperativo.ADMIN_SUCURSAL
                        && p.getSucursalRegistroId().equals(actor.sucursalId()))) {
                throw new RecursoNoEncontradoException("Producto no encontrado");
            }
        }
        return p;
    }

    private static void exigirActor(ActorAutorizado actor) {
        if (actor == null) throw new PermisoDenegadoException("Inicia sesión");
    }

    private static void exigirAdministrador(ActorAutorizado actor) {
        exigirActor(actor);
        if (actor.rol() != RolOperativo.ADMIN_SUCURSAL && actor.rol() != RolOperativo.GERENCIA)
            throw new PermisoDenegadoException("Esta acción requiere Administración o Gerencia");
    }

    private static void exigirSucursalAdministrada(ActorAutorizado actor, ProductoEntity p) {
        // Gerencia may consult the entire business, but only the branch admin edits catalog.
        if (actor.rol() != RolOperativo.ADMIN_SUCURSAL
                || !p.getSucursalRegistroId().equals(actor.sucursalId())) {
            throw new PermisoDenegadoException("Solo Administración de la sucursal de registro puede modificar este producto");
        }
    }

    private static void exigirCatalogado(ProductoEntity p) {
        exigir(!p.isPendienteCatalogo(), "Un producto pendiente se activa únicamente al confirmar la recepción");
    }

    private static String texto(String valor, String campo, int minimo, int maximo) {
        String limpio = valor == null ? "" : valor.strip();
        exigir(limpio.length() >= minimo && limpio.length() <= maximo,
                "El campo " + campo + " debe tener entre " + minimo + " y " + maximo + " caracteres");
        return limpio;
    }

    private static void exigir(boolean condicion, String mensaje) {
        if (!condicion) throw new ReglaNegocioException(mensaje);
    }

    private static ProductoDetalleResponse convertir(ProductoEntity p) {
        return new ProductoDetalleResponse(p.getId(), p.getCodigo(), p.getNombre(), p.getCategoria(),
                p.getMinimo(), p.getQrVinculado(), p.getSucursalRegistroId(), p.isActivo());
    }
}
