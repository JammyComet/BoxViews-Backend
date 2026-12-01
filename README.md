# BoxView Backend — paso 1

Backend independiente para **BoxView**: **Java 21 + Spring Boot 3.5.16 + Maven**.
Esta es la **primera entrega incremental**, no el backend terminado.

## Lo que funciona en el paso 1

- Arranque de Spring Boot.
- Controlador HTTP `EstadoController`.
- `GET /api/estado` devuelve `{"aplicacion":"BoxView Backend","estado":"OK"}`.
- Una prueba del controlador (`EstadoControllerTest`).

**Aún no hay** solicitudes, `Service`, `Repository`, MySQL, Docker, Retrofit ni despliegue.
Es intencional: agregaremos y probaremos cada capa en su propio commit.

## Ejecutar en IntelliJ IDEA

1. Instalar/configurar **JDK 21**.
2. Abrir la carpeta `boxview-backend` como proyecto **Maven** (la carpeta que contiene `pom.xml`).
3. Esperar a que Maven descargue las dependencias.
4. Ejecutar el `main` de `BoxViewBackendApplication.java`.
5. Abrir: http://localhost:8080/api/estado

Alternativa desde terminal con Maven instalado:

```powershell
mvn spring-boot:run
```

Para las pruebas:

```powershell
mvn test
```

## Primer commit sugerido

Desde la carpeta `boxview-backend`:

```powershell
git init
git add .
git commit -m "feat: iniciar backend Spring Boot y controlador de estado"
git branch -M main
```

Crear **un repositorio vacío** en GitHub con nombre `boxview-backend`.
Para publicarlo, sustituir `TU_USUARIO` por el usuario real:

```powershell
git remote add origin https://github.com/TU_USUARIO/boxview-backend.git
git push -u origin main
```

**Importante:** es independiente del proyecto Android, que sigue en su propio repositorio.
Enlazar los dos repositorios en sus respectivos README para cumplir la entrega.
No subir `target/`, `.env`, contraseñas reales ni llaves privadas.

## Próximas etapas (no implementadas aquí)

2. Entidades y DTO del flujo de solicitudes de abastecimiento.
3. Persistencia remota: MySQL + JPA/Repository, con Docker Compose.
4. Service y reglas de negocio: origen Bodega o Administración, sucursal, precio, aprobación de Gerencia, recepción y QR.
5. Controller CRUD de solicitudes conectado a Service.
6. Pruebas y seguridad; luego conexión Android con Retrofit.
7. API pública externa, integración completa, firma APK y documentación final.

La plataforma de despliegue (por ejemplo Render) se evaluará al final.
