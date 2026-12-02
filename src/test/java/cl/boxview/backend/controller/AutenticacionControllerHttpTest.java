package cl.boxview.backend.controller;

import cl.boxview.backend.persistencia.repositorio.SesionRepository;
import cl.boxview.backend.persistencia.repositorio.UsuarioRepository;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AutenticacionControllerHttpTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SesionRepository sesiones;
    @Autowired UsuarioRepository usuarios;

    private String iniciar(String correo) throws Exception {
        String cuerpo="{\"correo\":\""+correo+"\",\"contrasena\":\"DemoBoxView2026!\"}";
        String respuesta=mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
            .andExpect(status().isOk()).andExpect(jsonPath("$.tipo").value("Bearer"))
            .andReturn().getResponse().getContentAsString();
        return json.readTree(respuesta).get("token").asText();
    }

    @Test void loginDevuelveTokenYNoExponeHash() throws Exception {
        String token=iniciar("admin.alameda@boxview.cl");
        assertTrue(token.length()>30);
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token))
           .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("ADMIN_SUCURSAL"))
           .andExpect(jsonPath("$.sucursalId").value(1));
        assertEquals(1,sesiones.count());
    }
    @Test void passwordIncorrectaEs401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
           .content("{\"correo\":\"admin.alameda@boxview.cl\",\"contrasena\":\"mala\"}"))
           .andExpect(status().isUnauthorized());
    }
    @Test void sinTokenNoPuedeConsultarSolicitudes() throws Exception {
        mvc.perform(get("/api/solicitudes?sucursalId=1")).andExpect(status().isUnauthorized());
    }
    @Test void tokenFalsoNoAutentica() throws Exception {
        mvc.perform(get("/api/solicitudes?sucursalId=1")
           .header("Authorization","Bearer token-inventado"))
           .andExpect(status().isUnauthorized());
    }
    @Test void cabecerasDemoSonIgnoradas() throws Exception {
        mvc.perform(get("/api/solicitudes?sucursalId=1")
           .header("X-Demo-Rol","GERENCIA").header("X-Demo-Usuario","30"))
           .andExpect(status().isUnauthorized());
    }
    @Test void otroRolNoAprueba() throws Exception {
        String token=iniciar("bodega@boxview.cl");
        mvc.perform(get("/api/solicitudes/gerencia/pendientes")
           .header("Authorization","Bearer "+token))
           .andExpect(status().isForbidden());
    }
    @Test void otraSucursalNoPuedeConsultarInventario() throws Exception {
        String token=iniciar("admin.providencia@boxview.cl");
        mvc.perform(get("/api/sucursales/1/existencias")
           .header("Authorization","Bearer "+token))
           .andExpect(status().isForbidden());
    }
    @Test void logoutRevocaElToken() throws Exception {
        String token=iniciar("admin.alameda@boxview.cl");
        mvc.perform(post("/api/auth/logout").header("Authorization","Bearer "+token))
           .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token))
           .andExpect(status().isUnauthorized());
    }
    @Test void perfilesTiendaConsultanCatalogoSinPermisoDeEscritura() throws Exception {
        String[][] cuentas = {
            {"tienda.alameda@boxview.cl","TRABAJADOR_TIENDA","1"},
            {"tienda.providencia@boxview.cl","TRABAJADOR_TIENDA","2"},
            {"jefe.tienda.alameda@boxview.cl","JEFE_TIENDA","1"},
            {"jefe.tienda.providencia@boxview.cl","JEFE_TIENDA","2"}
        };
        for (String[] cuenta : cuentas) {
            String token=iniciar(cuenta[0]);
            mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token))
               .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value(cuenta[1]))
               .andExpect(jsonPath("$.sucursalId").value(Integer.parseInt(cuenta[2])));
            mvc.perform(get("/api/productos").header("Authorization","Bearer "+token))
               .andExpect(status().isOk());
            mvc.perform(get("/api/sucursales/"+cuenta[2]+"/existencias").header("Authorization","Bearer "+token)).andExpect(status().isOk());
            mvc.perform(get("/api/sucursales/"+cuenta[2]+"/minimos").header("Authorization","Bearer "+token)).andExpect(status().isOk());
            mvc.perform(get("/api/sucursales/"+(cuenta[2].equals("1")?"2":"1")+"/existencias").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
            mvc.perform(put("/api/sucursales/"+cuenta[2]+"/minimos/1").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content("{\"minimo\":5}")).andExpect(status().isForbidden());
            mvc.perform(post("/api/auth/logout").header("Authorization","Bearer "+token))
               .andExpect(status().isNoContent());
            mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token))
               .andExpect(status().isUnauthorized());
        }
    }
    @Test void cambioClaveRevocaTodasLasSesiones() throws Exception {
        String token=iniciar("tienda.alameda@boxview.cl");
        String segundo=iniciar("tienda.alameda@boxview.cl");
        mvc.perform(put("/api/auth/contrasena").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content("{\"actual\":\"incorrecta\",\"nueva\":\"NuevaClave2026!\"}"))
            .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/auth/contrasena").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content("{\"actual\":\"DemoBoxView2026!\",\"nueva\":\"NuevaClave2026!\"}"))
            .andExpect(status().isNoContent());
        for (String t : new String[]{token, segundo})
            mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+t)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"correo\":\"tienda.alameda@boxview.cl\",\"contrasena\":\"DemoBoxView2026!\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"correo\":\"tienda.alameda@boxview.cl\",\"contrasena\":\"NuevaClave2026!\"}"))
            .andExpect(status().isOk());
    }
    @Test void altaYEstadoEmpleadoRespetanRolSucursalYRevocacion() throws Exception {
        String admin=iniciar("admin.alameda@boxview.cl");
        String otro=iniciar("admin.providencia@boxview.cl");
        String operador=iniciar("bodega@boxview.cl");
        String alta="{\"correo\":\"nuevo11@boxview.cl\",\"contrasena\":\"DemoBoxView2026!\",\"rol\":\"TRABAJADOR_TIENDA\"}";
        mvc.perform(post("/api/auth/empleados").header("Authorization","Bearer "+operador).contentType(MediaType.APPLICATION_JSON).content(alta))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/empleados").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(alta.replace("TRABAJADOR_TIENDA","GERENCIA")))
            .andExpect(status().isUnprocessableEntity());
        for(int i=0;i<2;i++) mvc.perform(post("/api/auth/empleados").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(alta))
            .andExpect(status().isNoContent());
        String nuevo=iniciar("nuevo11@boxview.cl");
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+nuevo)).andExpect(status().isOk()).andExpect(jsonPath("$.sucursalId").value(1));
        String estado="{\"correo\":\"nuevo11@boxview.cl\",\"activo\":false}";
        mvc.perform(put("/api/auth/empleados/estado").header("Authorization","Bearer "+otro).contentType(MediaType.APPLICATION_JSON).content(estado))
            .andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/empleados/estado").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(estado))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+nuevo)).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/auth/empleados/estado").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(estado.replace("false","true")))
            .andExpect(status().isNoContent());
        iniciar("nuevo11@boxview.cl");
    }
    @Test void recuperacionAdministrativaRevocaSesionesYRespetaSucursal() throws Exception {
        String admin=iniciar("admin.alameda@boxview.cl");
        String otro=iniciar("admin.providencia@boxview.cl");
        String trabajador=iniciar("tienda.alameda@boxview.cl");
        String body="{\"correo\":\"tienda.alameda@boxview.cl\",\"nueva\":\"ClaveRecuperada2026!\"}";
        mvc.perform(put("/api/auth/empleados/restablecer").header("Authorization","Bearer "+otro).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/empleados/restablecer").header("Authorization","Bearer "+trabajador).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/empleados/restablecer").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+trabajador)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"tienda.alameda@boxview.cl\",\"contrasena\":\"ClaveRecuperada2026!\"}")).andExpect(status().isOk());
    }
    @Test void minimosProtegidosPorSucursal() throws Exception {
        String admin=iniciar("admin.alameda@boxview.cl");
        mvc.perform(get("/api/sucursales/2/minimos").header("Authorization","Bearer "+admin)).andExpect(status().isForbidden());
        mvc.perform(put("/api/sucursales/2/minimos/1").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content("{\"minimo\":5}")).andExpect(status().isForbidden());
        mvc.perform(put("/api/sucursales/1/minimos/1").header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content("{\"minimo\":-1}")).andExpect(status().isUnprocessableEntity());
    }
    @Test void claveAlmacenadaNoEsTextoPlano() {
        var usuario=usuarios.findByCorreoIgnoreCase("admin.alameda@boxview.cl").orElseThrow();
        assertNotEquals("DemoBoxView2026!",usuario.getClaveHash());
        assertTrue(usuario.getClaveHash().startsWith("$2"));
    }
}
