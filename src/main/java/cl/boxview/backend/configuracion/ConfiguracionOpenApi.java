package cl.boxview.backend.configuracion;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class ConfiguracionOpenApi {
    private static final String SESION = "sesionBearer";

    @Bean
    OpenAPI boxViewOpenApi() {
        return new OpenAPI()
                .info(new Info().title("BoxView API").version("1.0")
                        .description("Gestión de catálogo, inventario, abastecimiento y cuentas. "
                                + "Inicia sesión en /api/auth/login y utiliza el token en Authorize."))
                .components(new Components().addSecuritySchemes(SESION, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer")
                        .description("Token de sesión devuelto por el endpoint de inicio de sesión.")))
                .addSecurityItem(new SecurityRequirement().addList(SESION));
    }

    @Bean
    OpenApiCustomizer operacionesPublicas() {
        return api -> {
            var estado = api.getPaths().get("/api/estado");
            if (estado != null && estado.getGet() != null) estado.getGet().setSecurity(List.of());
            var login = api.getPaths().get("/api/auth/login");
            if (login != null && login.getPost() != null) login.getPost().setSecurity(List.of());
        };
    }
}
