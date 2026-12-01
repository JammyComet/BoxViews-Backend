package cl.boxview.backend.servicio;

import cl.boxview.backend.dto.CotizarSolicitudRequest;
import cl.boxview.backend.dto.CrearSolicitudRequest;
import cl.boxview.backend.dto.DecisionGerenciaRequest;
import cl.boxview.backend.dto.LineaSolicitudRequest;
import cl.boxview.backend.dto.NuevoProductoRequest;
import cl.boxview.backend.dto.PrecioLineaRequest;
import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.modelo.OrigenSolicitud;
import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import cl.boxview.backend.persistencia.repositorio.ExistenciaRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import cl.boxview.backend.persistencia.repositorio.SolicitudRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Tests del Service con repositorios JPA reales y H2 en memoria (sin Docker). */
@SpringBootTest
@Transactional
class AbastecimientoServiceTest {
    @Autowired AbastecimientoService servicio;
    @Autowired ProductoRepository productos;
    @Autowired SolicitudRepository solicitudes;
    @Autowired ExistenciaRepository existencias;

    private static final ActorAutorizado JEFE =
            new ActorAutorizado(10L, 1L, RolOperativo.JEFE_BODEGA);
    private static final ActorAutorizado ADMIN =
            new ActorAutorizado(20L, 1L, RolOperativo.ADMIN_SUCURSAL);
    private static final ActorAutorizado ADMIN_OTRA =
            new ActorAutorizado(21L, 2L, RolOperativo.ADMIN_SUCURSAL);
    private static final ActorAutorizado GERENCIA =
            new ActorAutorizado(30L, null, RolOperativo.GERENCIA);

    private ProductoEntity catalogoActivo(String codigo) {
        ProductoEntity p = new ProductoEntity(codigo, "Polera de prueba", "Ropa", 5, 1L);
        p.setPendienteCatalogo(false);
        return productos.saveAndFlush(p);
    }

    private CrearSolicitudRequest desdeBodega(Long productoId) {
        return new CrearSolicitudRequest(1L, 1L, OrigenSolicitud.BODEGA, "Reposición de stock",
                null, List.of(new LineaSolicitudRequest(productoId, null, 12, null)));
    }

    private CrearSolicitudRequest desdeAdminNuevo(String nombre) {
        return new CrearSolicitudRequest(1L, 1L, OrigenSolicitud.ADMINISTRACION,
                "Nueva temporada de productos", "Distribuidora Textil",
                List.of(new LineaSolicitudRequest(null,
                        new NuevoProductoRequest(nombre, "Poleras", 5), 30, 9990L)));
    }

    @Test
    void bodegaGuardaSolicitudPendienteSinProveedorNiPrecios() {
        ProductoEntity p = catalogoActivo("ROP-001");
        var creada = servicio.crear(desdeBodega(p.getId()), JEFE);
        assertNotNull(creada.id());
        assertEquals(EstadoSolicitud.PENDIENTE_ADMIN, creada.estado());
        assertNull(creada.proveedorCotizado());
        assertNull(creada.lineas().getFirst().precioUnitarioCotizado());
    }

    @Test
    void adminCreaProductoNuevoConROPYPasaAGerenciaSinActivarlo() {
        var creada = servicio.crear(desdeAdminNuevo("Polera Azul"), ADMIN);
        assertEquals(EstadoSolicitud.EN_GERENCIA, creada.estado());
        assertEquals("Distribuidora Textil", creada.proveedorCotizado());
        ProductoEntity producto = productos.findById(creada.lineas().getFirst().productoId()).orElseThrow();
        assertTrue(producto.getCodigo().startsWith("ROP-"));
        assertTrue(producto.isPendienteCatalogo());
        assertNull(producto.getQrVinculado());
        assertTrue(productos.findByPendienteCatalogoFalseOrderByNombreAsc().isEmpty());
        assertTrue(existencias.findAll().isEmpty());
    }

    @Test
    void asignaCodigosRopDistintosSinReciclar() {
        var a = servicio.crear(desdeAdminNuevo("Polera Azul"), ADMIN);
        var b = servicio.crear(desdeAdminNuevo("Polera Roja"), ADMIN);
        String ca = productos.findById(a.lineas().getFirst().productoId()).orElseThrow().getCodigo();
        String cb = productos.findById(b.lineas().getFirst().productoId()).orElseThrow().getCodigo();
        assertNotEquals(ca, cb);
    }

    @Test
    void rechazaPreciosDeBodegaYNoGuardaSolicitud() {
        ProductoEntity p = catalogoActivo("ROP-002");
        long previo = solicitudes.count();
        var mal = new CrearSolicitudRequest(1L, 1L, OrigenSolicitud.BODEGA,
                "Reposición de stock", null,
                List.of(new LineaSolicitudRequest(p.getId(), null, 10, 1000L)));
        assertThrows(ReglaNegocioException.class, () -> servicio.crear(mal, JEFE));
        assertEquals(previo, solicitudes.count());
    }

    @Test
    void rechazaUsuarioDeOtraSucursalYOrigenSuplantado() {
        var req = desdeAdminNuevo("Polera Nueva");
        assertThrows(ReglaNegocioException.class, () -> servicio.crear(req, ADMIN_OTRA));
        assertThrows(ReglaNegocioException.class, () -> servicio.crear(req, JEFE));
    }

    @Test
    void administraCotizacionDeBodegaYLaEnviaAGerencia() {
        var p = catalogoActivo("ROP-003");
        var creada = servicio.crear(desdeBodega(p.getId()), JEFE);
        Long idLinea = creada.lineas().getFirst().id();
        var cotizada = servicio.cotizar(creada.id(),
                new CotizarSolicitudRequest("Proveedor 123", List.of(new PrecioLineaRequest(idLinea, 15000L))),
                ADMIN);
        assertEquals(EstadoSolicitud.EN_GERENCIA, cotizada.estado());
        assertEquals(15000L, cotizada.lineas().getFirst().precioUnitarioCotizado());
        assertEquals(1, servicio.pendientesGerencia(GERENCIA).size());
    }

    @Test
    void noPermiteCotizacionParcialNiPorBodega() {
        var p = catalogoActivo("ROP-004");
        var creada = servicio.crear(desdeBodega(p.getId()), JEFE);
        var dto = new CotizarSolicitudRequest("Proveedor 123", List.of());
        assertThrows(ReglaNegocioException.class, () -> servicio.cotizar(creada.id(), dto, ADMIN));
        assertThrows(ReglaNegocioException.class, () -> servicio.cotizar(creada.id(), dto, JEFE));
        assertEquals(EstadoSolicitud.PENDIENTE_ADMIN, servicio.consultar(creada.id(), ADMIN).estado());
    }

    @Test
    void gerenciaApruebaPeroNoAumentaStockNiActivaProducto() {
        var creada = servicio.crear(desdeAdminNuevo("Polera Naranja"), ADMIN);
        var aprobada = servicio.decidir(creada.id(),
                new DecisionGerenciaRequest(DecisionGerenciaRequest.Decision.APROBAR, "OK"), GERENCIA);
        assertEquals(EstadoSolicitud.APROBADA, aprobada.estado());
        assertTrue(existencias.findAll().isEmpty());
        assertTrue(productos.findById(aprobada.lineas().getFirst().productoId()).orElseThrow().isPendienteCatalogo());
        assertThrows(ReglaNegocioException.class, () -> servicio.decidir(creada.id(),
                new DecisionGerenciaRequest(DecisionGerenciaRequest.Decision.APROBAR, ""), GERENCIA));
    }

    @Test
    void rechazaExigiendoJustificacionYNoDejaReevaluar() {
        var creada = servicio.crear(desdeAdminNuevo("Polera Gris"), ADMIN);
        assertThrows(ReglaNegocioException.class, () -> servicio.decidir(creada.id(),
                new DecisionGerenciaRequest(DecisionGerenciaRequest.Decision.RECHAZAR, ""), GERENCIA));
        var rechazada = servicio.decidir(creada.id(),
                new DecisionGerenciaRequest(DecisionGerenciaRequest.Decision.RECHAZAR, "Proveedor no confiable"), GERENCIA);
        assertEquals(EstadoSolicitud.RECHAZADA, rechazada.estado());
        assertEquals("Proveedor no confiable", rechazada.observacion());
    }

    @Test
    void soloGerenciaPuedeTomarDecision() {
        var creada = servicio.crear(desdeAdminNuevo("Polera Blanca"), ADMIN);
        assertThrows(ReglaNegocioException.class, () -> servicio.decidir(creada.id(),
                new DecisionGerenciaRequest(DecisionGerenciaRequest.Decision.APROBAR, ""), ADMIN));
    }

    @Test
    void noPermiteDuplicarProductosNuevosEnMismaSucursal() {
        servicio.crear(desdeAdminNuevo("Polera Violeta"), ADMIN);
        assertThrows(ReglaNegocioException.class,
                () -> servicio.crear(desdeAdminNuevo("Polera Violeta"), ADMIN));
    }

    @Test
    void consultaNoFiltraOtraSucursalCuandoEsGerencia() {
        var creada = servicio.crear(desdeAdminNuevo("Polera Amarilla"), ADMIN);
        assertEquals(1, servicio.pendientesGerencia(GERENCIA).size());
        assertThrows(ReglaNegocioException.class, () -> servicio.consultar(creada.id(), ADMIN_OTRA));
        assertEquals(creada.id(), servicio.consultar(creada.id(), GERENCIA).id());
    }
}
