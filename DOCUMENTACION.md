# Documentación técnica

## Entorno local

Java 21, Maven, Docker Desktop y MySQL 8.4. El perfil `local` escucha en 127.0.0.1:8080 y usa MySQL en el puerto 3307. Las cuentas iniciales se crean si no existen. No ejecutar `docker compose down -v` si se necesitan conservar los datos.

## API REST

Swagger UI y OpenAPI se habilitan con el perfil `local`. Para probar una operación protegida: ejecutar `POST /api/auth/login`, copiar el campo `token` de la respuesta y pegarlo en **Authorize**, sin el prefijo `Bearer`. Los roles y las sucursales siguen validándose en el servidor. Los endpoints de estado e inicio de sesión son públicos.

| Recurso | Ruta base |
|---|---|
| Estado | `/api/estado` |
| Autenticación y empleados | `/api/auth` |
| Productos | `/api/productos` |
| Abastecimiento y recepción | `/api/solicitudes` |
| Existencias | `/api/sucursales/{sucursalId}/existencias` |
| Mínimos | `/api/sucursales/{sid}/minimos` |

## Pruebas

`mvn clean verify` ejecuta JUnit y Mockito, con H2 para pruebas de integración, y genera el informe JaCoCo en `target/site/jacoco/index.html`.

## Alcance

Backend modular Spring Boot. No está separado en microservicios desplegables independientemente. Los flujos internos de traslado, ventas, inventario mensual, incidencias, reposición interna, informes y asignaciones detalladas todavía tienen operaciones en Room. No existe migración automática de datos locales a MySQL. La compilación y los resultados de las pruebas deben verificarse en el entorno de desarrollo.
