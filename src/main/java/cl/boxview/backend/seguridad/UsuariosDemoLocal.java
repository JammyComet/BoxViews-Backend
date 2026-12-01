package cl.boxview.backend.seguridad;

import cl.boxview.backend.persistencia.entidad.UsuarioEntity;
import cl.boxview.backend.persistencia.repositorio.UsuarioRepository;
import cl.boxview.backend.servicio.RolOperativo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import java.util.Locale;

/** Usuarios de práctica SOLO con perfil local. No crear contraseñas fijas en producción. */
@Configuration
@Profile("local")
public class UsuariosDemoLocal {
    @Bean
    ApplicationRunner usuariosLocales(UsuarioRepository repo,PasswordEncoder encoder,JdbcTemplate jdbc,
            @Value("${boxview.demo.password}") String clave) {
        return args -> {
            ampliarRolesMysqlLocal(jdbc);
            crear(repo,encoder,"admin.alameda@boxview.cl",clave,RolOperativo.ADMIN_SUCURSAL,1L);
            crear(repo,encoder,"admin.providencia@boxview.cl",clave,RolOperativo.ADMIN_SUCURSAL,2L);
            crear(repo,encoder,"jefe.bodega@boxview.cl",clave,RolOperativo.JEFE_BODEGA,1L);
            crear(repo,encoder,"jefe.providencia@boxview.cl",clave,RolOperativo.JEFE_BODEGA,2L);
            crear(repo,encoder,"bodega@boxview.cl",clave,RolOperativo.OPERADOR_BODEGA,1L);
            crear(repo,encoder,"bodega.providencia@boxview.cl",clave,RolOperativo.OPERADOR_BODEGA,2L);
            crear(repo,encoder,"gerencia@boxview.cl",clave,RolOperativo.GERENCIA,null);
            crear(repo,encoder,"tienda.alameda@boxview.cl",clave,RolOperativo.TRABAJADOR_TIENDA,1L);
            crear(repo,encoder,"tienda.providencia@boxview.cl",clave,RolOperativo.TRABAJADOR_TIENDA,2L);
            crear(repo,encoder,"jefe.tienda.alameda@boxview.cl",clave,RolOperativo.JEFE_TIENDA,1L);
            crear(repo,encoder,"jefe.tienda.providencia@boxview.cl",clave,RolOperativo.JEFE_TIENDA,2L);
        };
    }
    // Hibernate puede conservar el ENUM nativo creado en pasos anteriores. Ampliarlo antes del alta.
    private static void ampliarRolesMysqlLocal(JdbcTemplate jdbc) {
        String motor=jdbc.execute((ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());
        if (!"MySQL".equalsIgnoreCase(motor)) return;
        String tipo=jdbc.queryForObject("SELECT COLUMN_TYPE FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='usuarios' AND COLUMN_NAME='rol'",String.class);
        if (tipo!=null && tipo.toLowerCase(Locale.ROOT).startsWith("enum(") &&
                (!tipo.contains("'TRABAJADOR_TIENDA'") || !tipo.contains("'JEFE_TIENDA'"))) {
            jdbc.execute("ALTER TABLE usuarios MODIFY COLUMN rol ENUM('JEFE_BODEGA','OPERADOR_BODEGA'," +
                    "'ADMIN_SUCURSAL','GERENCIA','TRABAJADOR_TIENDA','JEFE_TIENDA') NOT NULL");
        }
    }
    private static void crear(UsuarioRepository repo,PasswordEncoder encoder,String correo,
                              String clave,RolOperativo rol,Long sucursal) {
        if (repo.findByCorreoIgnoreCase(correo).isEmpty()) {
            repo.save(new UsuarioEntity(correo,encoder.encode(clave),rol,sucursal));
        }
    }
}
