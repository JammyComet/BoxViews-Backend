package cl.boxview.backend.persistencia;

import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.modelo.OrigenSolicitud;
import cl.boxview.backend.persistencia.entidad.*;
import cl.boxview.backend.persistencia.repositorio.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.junit.jupiter.api.Assertions.*;

/** Tests de JPA usando H2 en memoria: no necesitan levantar MySQL. */
@DataJpaTest
class PersistenciaRepositoryTest {
    @Autowired ProductoRepository productos;
    @Autowired SolicitudRepository solicitudes;
    @Autowired LineaSolicitudRepository lineas;
    @Autowired ExistenciaRepository existencias;
    @Autowired EntityManager entityManager;

    private ProductoEntity producto(String codigo) {
        return productos.saveAndFlush(new ProductoEntity(codigo, "Polera azul", "Poleras", 5, 1L));
    }

    @Test
    void productoPendienteNoApareceEnCatalogoYSeBuscaPorCodigo() {
        ProductoEntity p = producto("ROP-011");
        assertEquals(p.getId(), productos.findByCodigo("ROP-011").orElseThrow().getId());
        assertTrue(productos.findByPendienteCatalogoFalseOrderByNombreAsc().isEmpty());
        assertTrue(productos.existsByCodigo("ROP-011"));
        assertNull(p.getQrVinculado());
    }

    @Test
    void codigoQrYCatalogoSePersistenIndependientemente() {
        ProductoEntity p = producto("ROP-012");
        p.setQrVinculado("QR-FISICO-001");
        p.setPendienteCatalogo(false);
        productos.saveAndFlush(p);
        entityManager.clear();

        var recargado = productos.findByQrVinculado("QR-FISICO-001").orElseThrow();
        assertEquals("ROP-012", recargado.getCodigo());
        assertFalse(recargado.isPendienteCatalogo());
        assertEquals(1, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
        assertFalse(productos.existsByQrVinculadoAndIdNot("QR-FISICO-001", recargado.getId()));
    }

    @Test
    void solicitudBodegaSinCotizarConLineaPersistida() {
        ProductoEntity p = producto("ROP-013");
        SolicitudEntity solicitud = new SolicitudEntity(1L, 1L, 7L,
                OrigenSolicitud.BODEGA, "Faltante de tallas", EstadoSolicitud.PENDIENTE_ADMIN);
        solicitud.agregarLinea(p, 10, null);
        Long id = solicitudes.saveAndFlush(solicitud).getId();
        entityManager.clear();

        var recuperada = solicitudes.findById(id).orElseThrow();
        assertEquals(EstadoSolicitud.PENDIENTE_ADMIN, recuperada.getEstado());
        assertNull(recuperada.getProveedorCotizado());
        assertNotNull(recuperada.getCreadaEn());
        var entradas = lineas.findBySolicitud_Id(id);
        assertEquals(1, entradas.size());
        assertEquals(10, entradas.get(0).getCantidad());
        assertNull(entradas.get(0).getPrecioUnitarioCotizado());
    }

    @Test
    void solicitudAdminCotizadaQuedaEnGerencia() {
        ProductoEntity p = producto("ROP-014");
        SolicitudEntity solicitud = new SolicitudEntity(2L, 3L, 8L,
                OrigenSolicitud.ADMINISTRACION, "Coleccion nueva", EstadoSolicitud.EN_GERENCIA);
        solicitud.setProveedorCotizado("Proveedor Textil");
        solicitud.agregarLinea(p, 30, 9990L);
        Long id = solicitudes.saveAndFlush(solicitud).getId();
        entityManager.clear();

        assertEquals(1, solicitudes.findByEstadoOrderByIdDesc(EstadoSolicitud.EN_GERENCIA).size());
        assertEquals(1, solicitudes.findBySucursalIdAndEstadoOrderByIdDesc(
                2L, EstadoSolicitud.EN_GERENCIA).size());
        assertTrue(solicitudes.findBySucursalIdOrderByIdDesc(1L).isEmpty());
        assertEquals("Proveedor Textil", solicitudes.findById(id).orElseThrow().getProveedorCotizado());
        assertEquals(9990L, lineas.findBySolicitud_Id(id).get(0).getPrecioUnitarioCotizado());
    }

    @Test
    void existenciasQuedanSeparadasPorSucursalYUbicacion() {
        ProductoEntity p = producto("ROP-015");
        existencias.saveAndFlush(new ExistenciaEntity(p, 1L, TipoUbicacion.BODEGA, 1L, 12));
        existencias.saveAndFlush(new ExistenciaEntity(p, 2L, TipoUbicacion.BODEGA, 2L, 3));
        existencias.saveAndFlush(new ExistenciaEntity(p, 1L, TipoUbicacion.TIENDA, 4L, 2));
        entityManager.clear();

        assertEquals(2, existencias.findBySucursalIdOrderByIdAsc(1L).size());
        assertEquals(3, existencias.findByProducto_IdAndSucursalIdAndTipoUbicacionAndUbicacionId(
                p.getId(), 2L, TipoUbicacion.BODEGA, 2L).orElseThrow().getCantidad());
    }
}
