package cl.boxview.backend.controller;

import cl.boxview.backend.persistencia.entidad.ExistenciaEntity;
import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import cl.boxview.backend.persistencia.entidad.TipoUbicacion;
import cl.boxview.backend.persistencia.repositorio.ExistenciaRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import cl.boxview.backend.seguridad.AutenticacionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tests HTTP + real security + H2. No MySQL or Docker needed for Maven tests. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ProductoControllerHttpTest {
    @Autowired MockMvc mvc;
    @Autowired ProductoRepository productos;
    @Autowired ExistenciaRepository existencias;
    @Autowired AutenticacionService autenticacion;

    private final Map<String, String> tokens = new HashMap<>();

    private MockHttpServletRequestBuilder como(MockHttpServletRequestBuilder req, String correo) {
        String token = tokens.computeIfAbsent(correo,
                c -> autenticacion.entrar(c, "DemoBoxView2026!").token());
        return req.header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req) {
        return como(req, "admin.alameda@boxview.cl");
    }

    private MockHttpServletRequestBuilder otroAdmin(MockHttpServletRequestBuilder req) {
        return como(req, "admin.providencia@boxview.cl");
    }

    private MockHttpServletRequestBuilder bodega(MockHttpServletRequestBuilder req) {
        return como(req, "jefe.bodega@boxview.cl");
    }

    private MockHttpServletRequestBuilder gerencia(MockHttpServletRequestBuilder req) {
        return como(req, "gerencia@boxview.cl");
    }

    private ProductoEntity producto(String codigo, String nombre, Long sucursal, boolean pendiente) {
        ProductoEntity p = new ProductoEntity(codigo, nombre, "Ropa", 2, sucursal);
        p.setPendienteCatalogo(pendiente);
        return productos.saveAndFlush(p);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String cuerpo) {
        return req.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static String url(ProductoEntity p) {
        return "/api/productos/" + p.getId();
    }

    @Test void catalogoMuestraActivosPeroNoPendientes() throws Exception {
        producto("ROP-8101", "Camisa verde", 1L, false);
        producto("ROP-8102", "Camisa reservada", 1L, true);
        mvc.perform(bodega(get("/api/productos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigo").value("ROP-8101"))
                .andExpect(jsonPath("$[0].activo").value(true));
    }

    @Test void buscaPorIdCodigoYQrYNoPermiteVerPendiente() throws Exception {
        ProductoEntity p = producto("ROP-8103", "Camisa QR", 1L, false);
        p.setQrVinculado("QR-8103");
        productos.saveAndFlush(p);
        mvc.perform(bodega(get(url(p))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Camisa QR"));
        mvc.perform(bodega(get("/api/productos/buscar").param("codigo", "rop-8103")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.codigo").value("ROP-8103"));
        mvc.perform(bodega(get("/api/productos/buscar").param("qr", "QR-8103")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.qrVinculado").value("QR-8103"));
        ProductoEntity reservado = producto("ROP-8104", "Camisa pendiente", 1L, true);
        mvc.perform(admin(get(url(reservado)))).andExpect(status().isNotFound());
        mvc.perform(admin(get("/api/productos/buscar").param("codigo", "ROP-8104")))
                .andExpect(status().isNotFound());
    }

    @Test void editarSoloCamposPermitidosYConservarRopQrYStock() throws Exception {
        ProductoEntity p = producto("ROP-8105", "Pantalon original", 1L, false);
        p.setQrVinculado("QR-ORIGINAL-8105");
        productos.saveAndFlush(p);
        existencias.saveAndFlush(new ExistenciaEntity(p, 1L, TipoUbicacion.BODEGA, 1L, 7));
        mvc.perform(admin(json(put(url(p)),
                "{\"nombre\":\"Pantalon editado\",\"categoria\":\"Uniformes\",\"minimo\":4," +
                "\"codigo\":\"ROP-9999\",\"qrVinculado\":\"QR-TRAMPA\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Pantalon editado"))
                .andExpect(jsonPath("$.codigo").value("ROP-8105"))
                .andExpect(jsonPath("$.qrVinculado").value("QR-ORIGINAL-8105"));
        assertEquals(7, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
        assertEquals("Uniformes", productos.findById(p.getId()).orElseThrow().getCategoria());
        assertEquals(4, productos.findById(p.getId()).orElseThrow().getMinimo());
    }

    @Test void validaCamposYNombreDuplicado() throws Exception {
        ProductoEntity p = producto("ROP-8106", "Camisa uno", 1L, false);
        producto("ROP-8107", "Camisa dos", 1L, false);
        mvc.perform(admin(json(put(url(p)), "{\"nombre\":\"  \" ,\"categoria\":\"Ropa\",\"minimo\":2}")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(json(put(url(p)), "{\"nombre\":\"Camisa dos\",\"categoria\":\"Ropa\",\"minimo\":2}")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(json(put(url(p)), "{\"nombre\":\"Camisa unica\",\"categoria\":\"Ropa\",\"minimo\":-1}")))
                .andExpect(status().isUnprocessableEntity());
        assertEquals("Camisa uno", productos.findById(p.getId()).orElseThrow().getNombre());
    }

    @Test void soloAdminDeSucursalDeRegistroEdita() throws Exception {
        ProductoEntity p = producto("ROP-8108", "Pantalon acceso", 1L, false);
        String cuerpo = "{\"nombre\":\"Pantalon nuevo\",\"categoria\":\"Ropa\",\"minimo\":2}";
        mvc.perform(bodega(json(put(url(p)), cuerpo))).andExpect(status().isForbidden());
        mvc.perform(otroAdmin(json(put(url(p)), cuerpo))).andExpect(status().isForbidden());
        mvc.perform(gerencia(json(put(url(p)), cuerpo))).andExpect(status().isForbidden());
        assertEquals("Pantalon acceso", productos.findById(p.getId()).orElseThrow().getNombre());
    }

    @Test void desactivarEsLogicoNoEliminaStockYSePuedeReactivar() throws Exception {
        ProductoEntity p = producto("ROP-8109", "Zapatos activos", 1L, false);
        existencias.saveAndFlush(new ExistenciaEntity(p, 1L, TipoUbicacion.BODEGA, 1L, 5));
        mvc.perform(admin(delete(url(p)))).andExpect(status().isNoContent());
        assertTrue(productos.findById(p.getId()).isPresent());
        assertEquals(5, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
        mvc.perform(bodega(get("/api/productos"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(admin(get(url(p)))).andExpect(jsonPath("$.activo").value(false));
        mvc.perform(bodega(get(url(p)))).andExpect(status().isNotFound());
        mvc.perform(admin(put(url(p) + "/reactivar")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(true));
        mvc.perform(bodega(get("/api/catalogo")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].codigo").value("ROP-8109"));
        assertEquals(5, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
    }

    @Test void inactivosSoloEnBandejaAdministrativaAutorizada() throws Exception {
        ProductoEntity a = producto("ROP-8110", "Camisa inactiva", 1L, false);
        producto("ROP-8111", "Camisa sede dos", 2L, false);
        mvc.perform(admin(delete(url(a)))).andExpect(status().isNoContent());
        mvc.perform(bodega(get("/api/productos").param("incluirInactivos", "true")))
                .andExpect(status().isForbidden());
        mvc.perform(admin(get("/api/productos").param("incluirInactivos", "true")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].activo").value(false));
        mvc.perform(gerencia(get("/api/productos").param("incluirInactivos", "true")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(otroAdmin(get(url(a)))).andExpect(status().isNotFound());
    }

    @Test void noPermiteEditarPendientesNiDesactivarDosVeces() throws Exception {
        ProductoEntity reservado = producto("ROP-8112", "Ropa en espera", 1L, true);
        mvc.perform(admin(json(put(url(reservado)),
                "{\"nombre\":\"Ropa revisada\",\"categoria\":\"Ropa\",\"minimo\":1}")))
                .andExpect(status().isUnprocessableEntity());
        ProductoEntity activo = producto("ROP-8113", "Ropa normal", 1L, false);
        mvc.perform(admin(delete(url(activo)))).andExpect(status().isNoContent());
        mvc.perform(admin(delete(url(activo)))).andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(json(put(url(activo)),
                "{\"nombre\":\"Cambio\",\"categoria\":\"Ropa\",\"minimo\":1}")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test void endpointsRequierenTokenYNoAceptanCrearProductosFueraDelAbastecimiento() throws Exception {
        mvc.perform(get("/api/productos")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Trampa\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(admin(json(post("/api/productos"), "{\"nombre\":\"Trampa\"}")))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test void busquedaIncorrectaYNoEncontrado() throws Exception {
        mvc.perform(admin(get("/api/productos/buscar")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(get("/api/productos/buscar").param("codigo", "ROP-2").param("qr", "X")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(get("/api/productos/999999"))).andExpect(status().isNotFound());
    }

    @Test void noSePuedeSolicitarUnProductoDesactivado() throws Exception {
        ProductoEntity p = producto("ROP-8114", "Producto sin compras", 1L, false);
        mvc.perform(admin(delete(url(p)))).andExpect(status().isNoContent());
        String solicitud = "{\"sucursalId\":1,\"bodegaId\":1,\"origen\":\"ADMINISTRACION\"," +
                "\"motivo\":\"Intento de compra\",\"proveedorCotizado\":\"Proveedor de ejemplo\"," +
                "\"lineas\":[{\"productoId\":" + p.getId() + ",\"cantidad\":3,\"precioUnitarioCotizado\":900}]}";
        mvc.perform(admin(json(post("/api/solicitudes"), solicitud)))
                .andExpect(status().isUnprocessableEntity());
    }
}
