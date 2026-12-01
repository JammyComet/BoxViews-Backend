package cl.boxview.backend.modelo;

import cl.boxview.backend.dto.CrearSolicitudRequest;
import cl.boxview.backend.dto.LineaSolicitudRequest;
import cl.boxview.backend.dto.NuevoProductoRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModelosAbastecimientoTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void estadosRespetanNombresQueUtilizaAndroid() {
        assertEquals("PENDIENTE_ADMIN", EstadoSolicitud.PENDIENTE_ADMIN.name());
        assertEquals("EN_GERENCIA", EstadoSolicitud.EN_GERENCIA.name());
        assertEquals("ENTREGA_PROGRAMADA", EstadoSolicitud.ENTREGA_PROGRAMADA.name());
        assertEquals("CON_DIFERENCIA", EstadoSolicitud.CON_DIFERENCIA.name());
    }

    @Test
    void productoNuevoConCodigoReservadoAunNoTieneQrNiStock() {
        Producto producto = new Producto(11L, "ROP-011", "Polera azul", "Poleras", 5,
                null, true, 1L);
        assertTrue(producto.pendienteCatalogo());
        assertNull(producto.qrVinculado());
        assertEquals(1L, producto.sucursalRegistroId());
    }

    @Test
    void bodegaPuedeCrearDtoSinCotizacion() {
        CrearSolicitudRequest solicitud = new CrearSolicitudRequest(1L, 1L,
                OrigenSolicitud.BODEGA, "Reposicion de inventario", null,
                List.of(new LineaSolicitudRequest(1L, null, 12, null)));
        assertNull(solicitud.proveedorCotizado());
        assertNull(solicitud.lineas().get(0).precioUnitarioCotizado());
    }

    @Test
    void administracionPuedeCotizarProductoNuevo() throws Exception {
        CrearSolicitudRequest solicitud = new CrearSolicitudRequest(1L, 1L,
                OrigenSolicitud.ADMINISTRACION, "Nueva linea de ropa", "Proveedor Demo",
                List.of(new LineaSolicitudRequest(null,
                        new NuevoProductoRequest("Polera azul", "Poleras", 5), 30, 9990L)));
        String json = mapper.writeValueAsString(solicitud);
        CrearSolicitudRequest restaurada = mapper.readValue(json, CrearSolicitudRequest.class);
        assertEquals(OrigenSolicitud.ADMINISTRACION, restaurada.origen());
        assertEquals("Proveedor Demo", restaurada.proveedorCotizado());
        assertEquals(9990L, restaurada.lineas().get(0).precioUnitarioCotizado());
        assertEquals("Polera azul", restaurada.lineas().get(0).nuevoProducto().nombre());
    }

    @Test
    void coleccionDeLineasNoSeModificaDesdeFuera() {
        var lineas = new ArrayList<LineaSolicitud>();
        lineas.add(new LineaSolicitud(1L, 2L, 3L, 10, 1000L));
        SolicitudAbastecimiento solicitud = new SolicitudAbastecimiento(2L, 1L, 1L,
                3L, OrigenSolicitud.BODEGA, "Faltantes", EstadoSolicitud.EN_GERENCIA,
                "Proveedor Demo", "", null, lineas);
        lineas.clear();
        assertEquals(1, solicitud.lineas().size());
        assertThrows(UnsupportedOperationException.class, () -> solicitud.lineas().clear());
    }
}
