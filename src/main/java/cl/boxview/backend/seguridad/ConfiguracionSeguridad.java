package cl.boxview.backend.seguridad;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class ConfiguracionSeguridad {
    @Bean
    PasswordEncoder passwordEncoder() {return new BCryptPasswordEncoder(10);}

    @Bean
    SecurityFilterChain filtro(HttpSecurity http, AutenticacionService sesiones) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable) // API sin cookies: token enviado explícitamente en header
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a->a
                .requestMatchers(HttpMethod.GET,"/swagger-ui.html","/swagger-ui/**",
                    "/v3/api-docs","/v3/api-docs/**","/v3/api-docs.yaml").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/estado").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/auth/me").authenticated()
                .requestMatchers(HttpMethod.POST,"/api/auth/logout").authenticated()
                .requestMatchers(HttpMethod.PUT,"/api/auth/contrasena").authenticated()
                .requestMatchers(HttpMethod.POST,"/api/auth/empleados").hasRole("ADMIN_SUCURSAL")
                .requestMatchers(HttpMethod.PUT,"/api/auth/empleados/estado","/api/auth/empleados/restablecer").hasRole("ADMIN_SUCURSAL")
                .requestMatchers(HttpMethod.GET,"/api/productos","/api/sucursales/*/existencias","/api/sucursales/*/minimos").authenticated()
                .requestMatchers(HttpMethod.PUT,"/api/sucursales/*/minimos/*").hasRole("ADMIN_SUCURSAL")
                .requestMatchers(HttpMethod.DELETE,"/api/sucursales/*/minimos/*").hasRole("ADMIN_SUCURSAL")
                // Las demás operaciones requieren sus roles específicos.
                .anyRequest().hasAnyRole("JEFE_BODEGA","OPERADOR_BODEGA","ADMIN_SUCURSAL","GERENCIA"))
            .exceptionHandling(e->e
                .authenticationEntryPoint((req,res,ex)->{
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"codigo\":\"NO_AUTENTICADO\",\"mensaje\":\"Inicia sesión con un token válido\"}");
                })
                .accessDeniedHandler((req,res,ex)->{
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"codigo\":\"ACCESO_DENEGADO\",\"mensaje\":\"No tienes permiso\"}");
                }))
            .addFilterBefore(new FiltroSesion(sesiones),UsernamePasswordAuthenticationFilter.class)
            .build();
    }
}
