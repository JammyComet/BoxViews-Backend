# BoxView Backend

API REST de gestión de inventario y abastecimiento. Java 21, Spring Boot y MySQL.

## Cuentas de demostración

Contraseña inicial local: `DemoBoxView2026!` (si no se ha modificado).

| Rol | Alameda | Providencia |
|---|---|---|
| Administración | admin.alameda@boxview.cl | admin.providencia@boxview.cl |
| Jefatura de bodega | jefe.bodega@boxview.cl | jefe.providencia@boxview.cl |
| Operador de bodega | bodega@boxview.cl | bodega.providencia@boxview.cl |
| Jefatura de tienda | jefe.tienda.alameda@boxview.cl | jefe.tienda.providencia@boxview.cl |
| Trabajador de tienda | tienda.alameda@boxview.cl | tienda.providencia@boxview.cl |
| Gerencia | gerencia@boxview.cl | — |

## Ejecución local

```powershell
docker compose up -d mysql
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

- Swagger: http://localhost:8080/swagger-ui/index.html
- OpenAPI: http://localhost:8080/v3/api-docs
- Estado: http://localhost:8080/api/estado

## Pruebas

```powershell
mvn clean verify
```

Informe JaCoCo: `target/site/jacoco/index.html`.

[Detalles de integración y pruebas](DOCUMENTACION.md).
