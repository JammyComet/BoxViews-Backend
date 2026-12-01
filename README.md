# BoxView Backend — paso 5: API REST local de abastecimiento

Proyecto **acumulativo** con **Java 21 + Spring Boot 3.5.16 + Maven**, MySQL 8.4 y Docker Compose. Conserva los pasos 1–4. **Este paso incorpora los endpoints HTTP del proceso de abastecimiento**, no la conexión con Android ni la autenticación de usuarios.

## Qué se agregó en el paso 5

- `SolicitudController`: seis rutas HTTP (`POST`, `GET`, `PUT`) que llaman al `AbastecimientoService` probado en el paso 4.
- `ActorResolver` y `ActorLocalDemoResolver`: para practicar llamadas con identidades **ficticias** solo desde la misma computadora, bajo el perfil `local`.
- `ApiErrorHandler`: errores JSON con `codigo`, `mensaje`, `estado`, `ruta` y `fecha`.
- `PermisoDenegadoException` y `RecursoNoEncontradoException`: permiten responder **403** y **404** sin confundirlos con reglas de negocio (**422**).
- `SolicitudControllerHttpTest`: **10 pruebas HTTP** usando `MockMvc` y H2 en memoria. Esperamos **33 pruebas** acumuladas (las 23 anteriores más 10 nuevas).

### Seguridad: MUY IMPORTANTE

**NO hay autenticación real todavía.** Las cabeceras `X-Demo-*` son simulaciones manipulables por cualquier proceso en el equipo. Por eso **todas las rutas del Controller están deshabilitadas salvo que actives expresamente el perfil `local`**, `application-local.properties` obliga al servidor a escuchar únicamente en `127.0.0.1` y el resolver rechaza direcciones remotas. **Nunca publicar ni desplegar el perfil `local`.** Más adelante reemplazaremos este resolver por una sesión verificada con Spring Security, roles y sucursales reales, antes de integrar Retrofit o exponer el servicio en Internet. El endpoint público `GET /api/estado` se mantiene.

## 1. Preparar el proyecto

Copia el contenido del ZIP sobre la carpeta `boxview-backend` del repositorio de los pasos anteriores. No borres la carpeta `.git` ni ejecutes otra vez `git init`.

En Docker Desktop, desde la carpeta que contiene `pom.xml`:

```powershell
docker compose up -d mysql
docker compose ps
```

El servicio `mysql` debe mostrar `healthy`; MySQL escucha en **localhost:3307**.

## 2. Ejecutar el backend con rutas de prueba

Para **habilitar las rutas de abastecimiento en la PC local**, detén la instancia de Spring Boot que ya tenías y ejecuta desde la terminal de IntelliJ:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

Alternativa desde IntelliJ: en **Run → Edit Configurations**, añade `-Dspring.profiles.active=local` a **VM options** de `BoxViewBackendApplication`; luego ejecuta `main()`.

Abre <http://localhost:8080/api/estado> y comprueba `{"estado":"OK", ...}`.

> Si ejecutas el backend sin perfil `local`, `/api/solicitudes` devolverá 404 a propósito. Es una barrera temporal hasta contar con autenticación real.

## 3. Endpoints disponibles en el perfil local

| Método | Ruta | Qué hace | Quién puede usarla (demostración local) |
|---|---|---|---|
| `POST` | `/api/solicitudes` | Crear desde Bodega (`PENDIENTE_ADMIN`) o Administración (`EN_GERENCIA`) | JEFE_BODEGA, ADMIN_SUCURSAL |
| `GET` | `/api/solicitudes?sucursalId=1` | Consultar solicitudes de una sucursal | Personal de la sucursal, Gerencia |
| `GET` | `/api/solicitudes/{id}` | Consultar detalles de la solicitud | Personal de la sucursal, Gerencia |
| `GET` | `/api/solicitudes/gerencia/pendientes` | Consultar bandeja de revisión | GERENCIA |
| `PUT` | `/api/solicitudes/{id}/cotizacion` | Cotizar una solicitud nacida en Bodega | ADMIN_SUCURSAL |
| `PUT` | `/api/solicitudes/{id}/decision` | Aprobar o rechazar una solicitud cotizada | GERENCIA |

El Service controla estados y sucursales. Los productos nuevos reciben un código ROP reservado, siguen **pendientes de catálogo** y no aumentan existencias. Las solicitudes rechazadas no se eliminan para conservar trazabilidad. En este paso NO se implementan entrega programada, recepción, QR, movimientos de stock, registro/login, ni CRUD completo de productos.

## 4. Probar una compra de Administración desde PowerShell

En una **segunda terminal PowerShell**, con el servidor arrancado en modo `local`:

```powershell
$admin = @{ "X-Demo-Usuario"="20"; "X-Demo-Rol"="ADMIN_SUCURSAL"; "X-Demo-Sucursal"="1" }
$gerencia = @{ "X-Demo-Usuario"="30"; "X-Demo-Rol"="GERENCIA" }

$datos = @{
    sucursalId = 1
    bodegaId = 1
    origen = "ADMINISTRACION"
    motivo = "Incorporar nuevas poleras para la sucursal"
    proveedorCotizado = "Textil Central"
    lineas = @(@{
        productoId = $null
        nuevoProducto = @{ nombre="Polera Demo Nueva"; categoria="Poleras"; minimo=5 }
        cantidad = 30
        precioUnitarioCotizado = 9990
    })
} | ConvertTo-Json -Depth 8

$nueva = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/solicitudes" `
    -Headers $admin -ContentType "application/json; charset=utf-8" -Body $datos
$nueva | ConvertTo-Json -Depth 8

Invoke-RestMethod -Uri "http://localhost:8080/api/solicitudes/gerencia/pendientes" -Headers $gerencia

$decision = '{"decision":"APROBAR","observacion":"Compra aprobada en prueba local"}'
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/solicitudes/$($nueva.id)/decision" `
    -Headers $gerencia -ContentType "application/json" -Body $decision
```

**Atención:** si repites exactamente el mismo POST con el mismo nombre de producto, el Service puede devolver `422` porque ya está reservado en la base de datos. Usa otro nombre, por ejemplo `Polera Demo Nueva 2`, para una segunda solicitud. **No borres el volumen Docker** para solucionar ese caso: contiene datos persistentes.

Para una solicitud de Bodega, usa el rol `JEFE_BODEGA`, origen `BODEGA` y deja proveedor y precio en `null`; Administración cotiza posteriormente con las IDs de las líneas devueltas por `POST`.

## 5. Tests y commit

```powershell
mvn clean test
```

Esperamos **33 pruebas** en total, `Failures: 0`, `Errors: 0` y `BUILD SUCCESS`. No necesitas MySQL para correr los tests, que emplean H2.

Desde **tu repositorio original con historial Git**:

```powershell
git status
git add src README.md
git commit -m "feat: exponer endpoints REST locales de abastecimiento"
git push
```

**No publiques el perfil local**, las credenciales de MySQL de desarrollo ni ficheros `.env` reales. Los encabezados demostrativos no se deben usar en la app Android.

## Próximos pasos

1. Seguridad/autenticación real, identidad y permisos de sucursal.
2. Gestión de catálogo/productos y CRUD adecuado a las reglas de negocio.
3. Entrega programada, recepción, QR y stock físico por ubicación.
4. Integración desde Android mediante Retrofit con sincronización y manejo de errores.
5. Backend en Docker completo, pruebas adicionales y despliegue seguro.
