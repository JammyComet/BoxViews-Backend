package cl.boxview.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class DocumentacionOpenApiTest {
    @Autowired MockMvc mvc;

    @Test void documentaLosEndpointsYLaAutorizacionBearer() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("BoxView API"))
                .andExpect(jsonPath("$.components.securitySchemes.sesionBearer.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/estado'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/productos'].get").exists());
    }

    @Test void swaggerNoDesprotegeElCatalogo() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/api/productos")).andExpect(status().isUnauthorized());
    }
}
