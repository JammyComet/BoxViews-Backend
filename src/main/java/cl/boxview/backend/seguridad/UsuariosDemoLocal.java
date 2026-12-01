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

/** Usuarios de práctica SOLO con perfil local. No crear contraseñas fijas en producción. */
@Configuration
@Profile("local")
public class UsuariosDemoLocal {
    @Bean
    ApplicationRunner usuariosLocales(UsuarioRepository repo,PasswordEncoder encoder,
            @Value("${boxview.demo.password}") String clave) {
        return args -> {
            crear(repo,encoder,"admin.alameda@boxview.cl",clave,RolOperativo.ADMIN_SUCURSAL,1L);
            crear(repo,encoder,"admin.providencia@boxview.cl",clave,RolOperativo.ADMIN_SUCURSAL,2L);
            crear(repo,encoder,"jefe.bodega@boxview.cl",clave,RolOperativo.JEFE_BODEGA,1L);
            crear(repo,encoder,"jefe.providencia@boxview.cl",clave,RolOperativo.JEFE_BODEGA,2L);
            crear(repo,encoder,"bodega@boxview.cl",clave,RolOperativo.OPERADOR_BODEGA,1L);
            crear(repo,encoder,"bodega.providencia@boxview.cl",clave,RolOperativo.OPERADOR_BODEGA,2L);
            crear(repo,encoder,"gerencia@boxview.cl",clave,RolOperativo.GERENCIA,null);
        };
    }
    private static void crear(UsuarioRepository repo,PasswordEncoder encoder,String correo,
                              String clave,RolOperativo rol,Long sucursal) {
        if (repo.findByCorreoIgnoreCase(correo).isEmpty()) {
            repo.save(new UsuarioEntity(correo,encoder.encode(clave),rol,sucursal));
        }
    }
}
