package cl.boxview.backend.controller;

import cl.boxview.backend.seguridad.AutenticacionService;
import cl.boxview.backend.persistencia.repositorio.ExistenciaRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API HTTP con H2 en memoria y Bearer autenticado mediante usuarios locales de prueba.
 * En tests no requiere Docker ni servidor externo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class SolicitudControllerHttpTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductoRepository productos;
    @Autowired ExistenciaRepository existencias;
    @Autowired AutenticacionService autenticacion;
    private final java.util.Map<String,String> tokens=new java.util.HashMap<>();
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder conToken(
       org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,String correo) {
        String token=tokens.computeIfAbsent(correo,c -> autenticacion.entrar(c,"DemoBoxView2026!").token());
        return req.header("Authorization","Bearer "+token);
    }

    private static final String URL = "/api/solicitudes";
    private static final String DESDE_ADMIN = """
            {"sucursalId":1,"bodegaId":1,"origen":"ADMINISTRACION",
             "motivo":"Incorporar nueva temporada primavera","proveedorCotizado":"Textil Central",
             "lineas":[{"productoId":null,"nuevoProducto":
             {"nombre":"Chaqueta edición demo","categoria":"Vestuario","minimo":5},
             "cantidad":20,"precioUnitarioCotizado":9990}]}
            """;
    private static final String DESDE_BODEGA = """
            {"sucursalId":1,"bodegaId":1,"origen":"BODEGA",
             "motivo":"Necesitamos nueva mercancía", "lineas":[
               {"productoId":null,"nuevoProducto":
                 {"nombre":"Polera solicitada en bodega","categoria":"Poleras","minimo":0},
                "cantidad":8,"precioUnitarioCotizado":null}]}
            """;

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder comoAdmin(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req) {
        return conToken(req,"admin.alameda@boxview.cl");
    }
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder comoBodega(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req) {
        return conToken(req,"jefe.bodega@boxview.cl");
    }
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder comoGerencia(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req) {
        return conToken(req,"gerencia@boxview.cl");
    }
    private Long crearAdmin() throws Exception {
        String cuerpo = mvc.perform(comoAdmin(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(DESDE_ADMIN)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith(URL + "/")))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(cuerpo).get("id").asLong();
    }

    @Test
    void administracionCreaEnGerenciaYReservaCatalogoSinStock() throws Exception {
        mvc.perform(comoAdmin(post(URL).contentType(MediaType.APPLICATION_JSON).content(DESDE_ADMIN)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("EN_GERENCIA"))
                .andExpect(jsonPath("$.origen").value("ADMINISTRACION"))
                .andExpect(jsonPath("$.proveedorCotizado").value("Textil Central"))
                .andExpect(jsonPath("$.lineas[0].precioUnitarioCotizado").value(9990));
        assertEquals(0, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
        assertEquals(0, existencias.count());
    }

    @Test
    void bodegaCreaYAdminCotizaEnDosPeticionHttp() throws Exception {
        String cuerpo = mvc.perform(comoBodega(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(DESDE_BODEGA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE_ADMIN"))
                .andReturn().getResponse().getContentAsString();
        JsonNode creada = json.readTree(cuerpo);
        Long solicitud = creada.get("id").asLong();
        Long linea = creada.get("lineas").get(0).get("id").asLong();
        String cotizacion = """
                {"proveedorCotizado":"Textil Andino", "precios":
                 [{"lineaId":%d,"precioUnitarioCotizado":8500}]}
                """.formatted(linea);
        mvc.perform(comoAdmin(put(URL + "/" + solicitud + "/cotizacion")
                .contentType(MediaType.APPLICATION_JSON).content(cotizacion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_GERENCIA"))
                .andExpect(jsonPath("$.lineas[0].precioUnitarioCotizado").value(8500));
    }

    @Test
    void gerenciaConsultaPendientesYApruebaSinAumentarStock() throws Exception {
        Long id = crearAdmin();
        mvc.perform(comoGerencia(get(URL + "/gerencia/pendientes")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.intValue()));
        mvc.perform(comoGerencia(put(URL + "/" + id + "/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"APROBAR\",\"observacion\":\"Cotización aceptada\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADA"));
        assertEquals(0, existencias.count());
        assertEquals(0, productos.findByPendienteCatalogoFalseOrderByNombreAsc().size());
    }

    @Test
    void lecturaDeSolicitudRestringidaPorSucursal() throws Exception {
        Long id = crearAdmin();
        mvc.perform(comoAdmin(get(URL + "/" + id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.intValue()));
        mvc.perform(conToken(get(URL + "/" + id),"admin.providencia@boxview.cl"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @Test
    void bodegaNoPuedeAprobar() throws Exception {
        Long id = crearAdmin();
        mvc.perform(comoBodega(put(URL + "/" + id + "/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"APROBAR\",\"observacion\":\"\"}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void rechazaDatosIncompletosYReportaErrorLegible() throws Exception {
        mvc.perform(comoAdmin(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"sucursalId\":1,\"bodegaId\":1,\"origen\":\"ADMINISTRACION\",\"motivo\":\"X\",\"lineas\":[]}")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("REGLA_NEGOCIO"))
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void rechazaJsonMalformado() throws Exception {
        mvc.perform(comoAdmin(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{mal json}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("JSON_INVALIDO"));
    }

    @Test
    void cabecerasFalsasNoOtorganIdentidad() throws Exception {
        mvc.perform(get(URL + "?sucursalId=1")
                .header("X-Demo-Usuario","20")
                .header("X-Demo-Rol","ADMIN_SUCURSAL")
                .header("X-Demo-Sucursal","1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void consultaInexistenteRetorna404() throws Exception {
        mvc.perform(comoAdmin(get(URL + "/9999999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_ENCONTRADO"));
    }

    @Test
    void listaFiltradaNoPermiteConsultarSucursalAjena() throws Exception {
        crearAdmin();
        mvc.perform(comoAdmin(get(URL + "?sucursalId=1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sucursalId").value(1));
        mvc.perform(comoAdmin(get(URL + "?sucursalId=2")))
                .andExpect(status().isForbidden());
    }
}
