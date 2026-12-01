package cl.boxview.backend.controller;

import cl.boxview.backend.persistencia.repositorio.ExistenciaRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import cl.boxview.backend.persistencia.repositorio.RecepcionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Flujo completo en HTTP real (MockMvc) contra H2; sin Docker. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class RecepcionControllerHttpTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductoRepository productos;
    @Autowired ExistenciaRepository existencias;
    @Autowired RecepcionRepository recepciones;

    private static final String SOL = "/api/solicitudes";

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req) {
        return req.header("X-Demo-Usuario", "20")
                .header("X-Demo-Rol", "ADMIN_SUCURSAL")
                .header("X-Demo-Sucursal", "1");
    }
    private MockHttpServletRequestBuilder jefe(MockHttpServletRequestBuilder req) {
        return req.header("X-Demo-Usuario", "10")
                .header("X-Demo-Rol", "JEFE_BODEGA")
                .header("X-Demo-Sucursal", "1");
    }
    private MockHttpServletRequestBuilder operador(MockHttpServletRequestBuilder req) {
        return req.header("X-Demo-Usuario", "11")
                .header("X-Demo-Rol", "OPERADOR_BODEGA")
                .header("X-Demo-Sucursal", "1");
    }
    private MockHttpServletRequestBuilder gerencia(MockHttpServletRequestBuilder req) {
        return req.header("X-Demo-Usuario", "30")
                .header("X-Demo-Rol", "GERENCIA");
    }
    private JsonNode ejecutar(MockHttpServletRequestBuilder req, int status) throws Exception {
        return json.readTree(mvc.perform(req).andExpect(status().is(status))
                .andReturn().getResponse().getContentAsString());
    }
    private static MockHttpServletRequestBuilder cuerpo(MockHttpServletRequestBuilder req, String json) {
        return req.contentType(MediaType.APPLICATION_JSON).content(json);
    }
    private JsonNode crear(String nombre, int cantidad) throws Exception {
        String payload = """
            {"sucursalId":1,"bodegaId":1,"origen":"ADMINISTRACION",
             "motivo":"Reponer mercaderia de sucursal", "proveedorCotizado":"Textil Central",
             "lineas":[{"nuevoProducto":{"nombre":"%s","categoria":"Poleras","minimo":2},
                        "cantidad":%d,"precioUnitarioCotizado":9000}]}
            """.formatted(nombre, cantidad);
        return ejecutar(admin(cuerpo(post(SOL),payload)), 201);
    }
    private void aprobar(Long id) throws Exception {
        mvc.perform(gerencia(cuerpo(put(SOL + "/" + id + "/decision"),
                "{\"decision\":\"APROBAR\",\"observacion\":\"Bien\"}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("APROBADA"));
    }
    private void programar(Long id) throws Exception {
        mvc.perform(admin(cuerpo(put(SOL + "/" + id + "/programacion"),
                "{\"entregaCajaId\":777}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENTREGA_PROGRAMADA"));
    }
    private void llegada(Long id) throws Exception {
        mvc.perform(operador(cuerpo(post(SOL + "/" + id + "/llegada"),
                "{\"observacion\":\"Llegada sin danos\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etapa").value("LLEGADA_REGISTRADA"));
    }
    private void qr(Long id, Long producto, String codigo) throws Exception {
        mvc.perform(jefe(cuerpo(put(SOL + "/" + id + "/productos/" + producto + "/qr"),
                "{\"qr\":\"" + codigo + "\"}")))
                .andExpect(status().isOk());
    }
    private JsonNode confirmar(Long solicitud, Long linea, int cantidad) throws Exception {
        return ejecutar(jefe(cuerpo(post(SOL + "/" + solicitud + "/recepcion"),
                "{\"lineas\":[{\"lineaId\":" + linea + ",\"cantidadRecibida\":" + cantidad + "}]}")), 200);
    }
    private JsonNode listo(String nombre, int cantidad) throws Exception {
        JsonNode nuevo = crear(nombre, cantidad);
        Long id = nuevo.get("id").asLong();
        aprobar(id); programar(id); llegada(id);
        return nuevo;
    }

    @Test
    void aprobarYProgramarNoDaStockNiActivaCatalogo() throws Exception {
        JsonNode nuevo = crear("Polera programa A", 8);
        Long id = nuevo.get("id").asLong();
        aprobar(id);
        programar(id);
        assertEquals(0, existencias.count());
        assertEquals(0, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
    }

    @Test
    void llegadaRegistradaNoDaStockYSePuedeConsultar() throws Exception {
        JsonNode nuevo = listo("Polera llegada B", 8);
        Long id = nuevo.get("id").asLong();
        assertEquals(0, existencias.count());
        assertEquals(0, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
        mvc.perform(operador(get(SOL + "/" + id + "/recepcion")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etapa").value("LLEGADA_REGISTRADA"));
        assertEquals(1, recepciones.count());
    }

    @Test
    void recepcionCompletaActivaProductoYAcreditaEnBodega() throws Exception {
        JsonNode nuevo = listo("Polera completa C", 8);
        Long id = nuevo.get("id").asLong();
        Long linea = nuevo.get("lineas").get(0).get("id").asLong();
        Long producto = nuevo.get("lineas").get(0).get("productoId").asLong();
        qr(id, producto, "BOX-QR-C");
        JsonNode resultado = confirmar(id, linea, 8);
        assertEquals("RECIBIDA", resultado.get("estadoSolicitud").asText());
        assertEquals("CONFIRMADA", resultado.get("etapa").asText());
        assertEquals(8, resultado.get("lineas").get(0).get("cantidadRecibida").asInt());
        assertEquals(1, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
        assertEquals(8, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
        mvc.perform(admin(get("/api/catalogo")))
                .andExpect(jsonPath("$[0].qrVinculado").value("BOX-QR-C"));
        mvc.perform(admin(get("/api/sucursales/1/existencias")))
                .andExpect(jsonPath("$[0].tipoUbicacion").value("BODEGA"))
                .andExpect(jsonPath("$[0].cantidad").value(8));
    }

    @Test
    void impideSumarDosVecesLaMismaRecepcion() throws Exception {
        JsonNode nuevo = listo("Polera doble D", 7);
        Long id = nuevo.get("id").asLong();
        Long linea = nuevo.get("lineas").get(0).get("id").asLong();
        Long producto = nuevo.get("lineas").get(0).get("productoId").asLong();
        qr(id, producto, "BOX-QR-D");
        confirmar(id, linea, 7);
        mvc.perform(jefe(cuerpo(post(SOL + "/" + id + "/recepcion"),
                "{\"lineas\":[{\"lineaId\":" + linea + ",\"cantidadRecibida\":7}]}")))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(7, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
    }

    @Test
    void noSeConfirmaProductoNuevoSinQr() throws Exception {
        JsonNode nuevo = listo("Polera falta qr E", 7);
        Long id = nuevo.get("id").asLong();
        Long linea = nuevo.get("lineas").get(0).get("id").asLong();
        mvc.perform(jefe(cuerpo(post(SOL + "/" + id + "/recepcion"),
                "{\"lineas\":[{\"lineaId\":" + linea + ",\"cantidadRecibida\":7}]}")))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(0, existencias.count());
        assertEquals(0, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
    }

    @Test
    void recibeMenosYMarcaDiferencia() throws Exception {
        JsonNode nuevo = listo("Polera parcial F", 10);
        Long id = nuevo.get("id").asLong();
        Long linea = nuevo.get("lineas").get(0).get("id").asLong();
        Long producto = nuevo.get("lineas").get(0).get("productoId").asLong();
        qr(id, producto, "BOX-QR-F");
        assertEquals("CON_DIFERENCIA", confirmar(id, linea, 6).get("estadoSolicitud").asText());
        assertEquals(6, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
    }

    @Test
    void impideExcedenteYRecepcionCero() throws Exception {
        JsonNode nuevo = listo("Polera excedente G", 6);
        Long id = nuevo.get("id").asLong();
        Long linea = nuevo.get("lineas").get(0).get("id").asLong();
        Long producto = nuevo.get("lineas").get(0).get("productoId").asLong();
        qr(id, producto, "BOX-QR-G");
        for (int cantidad : new int[]{0, 7, -1}) {
            mvc.perform(jefe(cuerpo(post(SOL + "/" + id + "/recepcion"),
                    "{\"lineas\":[{\"lineaId\":" + linea + ",\"cantidadRecibida\":" + cantidad + "}]}")))
                    .andExpect(status().isUnprocessableEntity());
        }
        assertEquals(0, existencias.count());
    }

    @Test
    void impideQrDuplicadoYPermisosDeOtroRol() throws Exception {
        String solicitud = """
            {"sucursalId":1,"bodegaId":1,"origen":"ADMINISTRACION", "motivo":"Comprar dos nuevos productos",
            "proveedorCotizado":"Textil", "lineas":[
             {"nuevoProducto":{"nombre":"Polera QR X","categoria":"Vestuario","minimo":0},"cantidad":2,"precioUnitarioCotizado":900},
             {"nuevoProducto":{"nombre":"Polera QR Y","categoria":"Vestuario","minimo":0},"cantidad":2,"precioUnitarioCotizado":900}]}
            """;
        JsonNode nuevo = ejecutar(admin(cuerpo(post(SOL), solicitud)), 201);
        Long id = nuevo.get("id").asLong();
        Long p1 = nuevo.get("lineas").get(0).get("productoId").asLong();
        Long p2 = nuevo.get("lineas").get(1).get("productoId").asLong();
        aprobar(id); programar(id); llegada(id);
        mvc.perform(admin(cuerpo(put(SOL + "/" + id + "/productos/" + p1 + "/qr"),
                "{\"qr\":\"BOX-QR-X\"}")))
                .andExpect(status().isForbidden());
        qr(id, p1, "BOX-QR-X");
        mvc.perform(jefe(cuerpo(put(SOL + "/" + id + "/productos/" + p2 + "/qr"),
                "{\"qr\":\"BOX-QR-X\"}")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void noPermiteProgramarSinAprobacionDeGerencia() throws Exception {
        JsonNode nuevo = crear("Polera pendiente H", 6);
        Long id = nuevo.get("id").asLong();
        mvc.perform(admin(cuerpo(put(SOL + "/" + id + "/programacion"),
                "{\"entregaCajaId\":12}")))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(0, existencias.count());
    }

    @Test
    void noPermiteConfirmarSinRegistrarLlegada() throws Exception {
        JsonNode nuevo = crear("Polera espera H2", 6);
        Long id = nuevo.get("id").asLong();
        aprobar(id); programar(id);
        mvc.perform(jefe(cuerpo(post(SOL + "/" + id + "/recepcion"),
                "{\"lineas\":[]}")))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(0, existencias.count());
    }

    @Test
    void rechazaOtraSucursalParaLlegadasYStock() throws Exception {
        JsonNode nuevo = crear("Polera sucursal J", 6);
        Long id = nuevo.get("id").asLong();
        aprobar(id); programar(id);
        mvc.perform(post(SOL + "/" + id + "/llegada")
                .header("X-Demo-Usuario", "12").header("X-Demo-Rol", "OPERADOR_BODEGA")
                .header("X-Demo-Sucursal", "2")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/sucursales/2/existencias")
                .header("X-Demo-Usuario", "20").header("X-Demo-Rol", "ADMIN_SUCURSAL")
                .header("X-Demo-Sucursal", "1"))
                .andExpect(status().isForbidden());
        assertEquals(0, recepciones.count());
    }

    @Test
    void segundaCompraDelMismoProductoSumaStockSinVolverAVincularQr() throws Exception {
        JsonNode primera = listo("Polera existente K", 5);
        Long id1 = primera.get("id").asLong();
        Long linea1 = primera.get("lineas").get(0).get("id").asLong();
        Long producto = primera.get("lineas").get(0).get("productoId").asLong();
        qr(id1, producto, "BOX-QR-K");
        confirmar(id1, linea1, 5);
        String segundaPayload = """
          {"sucursalId":1,"bodegaId":1,"origen":"ADMINISTRACION", "motivo":"Reponer una polera existente",
           "proveedorCotizado":"Textil","lineas":[{"productoId":%d,"cantidad":4,"precioUnitarioCotizado":900}]}
          """.formatted(producto);
        JsonNode segunda = ejecutar(admin(cuerpo(post(SOL), segundaPayload)), 201);
        Long id2 = segunda.get("id").asLong();
        Long linea2 = segunda.get("lineas").get(0).get("id").asLong();
        aprobar(id2); programar(id2); llegada(id2);
        assertEquals("RECIBIDA", confirmar(id2, linea2, 4).get("estadoSolicitud").asText());
        assertEquals(9, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
    }
    @Test
    void noSeRegistraDosVecesLaMismaLlegada() throws Exception {
        JsonNode nuevo = listo("Polera llegada unica L", 4);
        Long id = nuevo.get("id").asLong();
        mvc.perform(operador(cuerpo(post(SOL + "/" + id + "/llegada"),
                "{\"observacion\":\"segunda llegada\"}")))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(1, recepciones.count());
        assertEquals(0, existencias.count());
    }

    @Test
    void lineaNuevaConCeroUnidadesPermaneceFueraDelCatalogo() throws Exception {
        String payload = """
             {"sucursalId":1,"bodegaId":1,"origen":"ADMINISTRACION", "motivo":"Compra de dos referencias nuevas",
              "proveedorCotizado":"Textil", "lineas":[
               {"nuevoProducto":{"nombre":"Polera parcial M1","categoria":"Poleras","minimo":1},"cantidad":4,"precioUnitarioCotizado":1000},
               {"nuevoProducto":{"nombre":"Polera parcial M2","categoria":"Poleras","minimo":1},"cantidad":4,"precioUnitarioCotizado":1000}]}
             """;
        JsonNode nuevo = ejecutar(admin(cuerpo(post(SOL),payload)), 201);
        Long id = nuevo.get("id").asLong();
        Long l1 = nuevo.get("lineas").get(0).get("id").asLong();
        Long l2 = nuevo.get("lineas").get(1).get("id").asLong();
        Long p1 = nuevo.get("lineas").get(0).get("productoId").asLong();
        Long p2 = nuevo.get("lineas").get(1).get("productoId").asLong();
        aprobar(id); programar(id); llegada(id); qr(id,p1,"BOX-QR-M1");
        String recibidas = "{\"lineas\":[{\"lineaId\":"+l1+",\"cantidadRecibida\":4},"
                +"{\"lineaId\":"+l2+",\"cantidadRecibida\":0}]}";
        mvc.perform(jefe(cuerpo(post(SOL+"/"+id+"/recepcion"),recibidas)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoSolicitud").value("CON_DIFERENCIA"));
        assertFalse(productos.findById(p1).orElseThrow().isPendienteCatalogo());
        assertTrue(productos.findById(p2).orElseThrow().isPendienteCatalogo());
        assertEquals(1, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
        assertEquals(1, existencias.count());
        assertEquals(4, existencias.findBySucursalIdOrderByIdAsc(1L).get(0).getCantidad());
    }

}
