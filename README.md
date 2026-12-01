# BoxView Backend — paso 8: catálogo editable (con historial)

Backend acumulativo de **Java 21 + Spring Boot 3.5.16 + MySQL 8.4**. Conserva todos los flujos de abastecimiento, aprobación, QR, recepción e inventario del paso 6. Esta etapa incorpora **Spring Security, contraseñas con BCrypt y sesiones Bearer opacas de 256 bits guardadas solo como SHA-256 en MySQL**. **No son JWT**: el servidor consulta MySQL en cada petición para validar y revocar sesiones. El usuario, rol y sucursal salen de la sesión; **ya no existe `X-Demo-*`**.

## 1. Actualizar y ejecutar

Copiar los archivos nuevos en el repositorio que tiene `.git`, **sin borrar `.git`**, detener el servidor anterior y sincronizar Maven. El archivo `ActorLocalDemoResolver.java` ahora es una clase inerte sin anotaciones de Spring para desactivar la antigua autenticación al copiar sobre el paso 6. No es necesario borrar el volumen de MySQL: JPA crea las tablas `usuarios` y `sesiones` junto con las existentes.

```powershell
docker compose up -d mysql
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

El perfil `local` limita el servidor a `127.0.0.1` y crea usuarios de prueba **solo si no existen**. Contraseña inicial de estos usuarios backend: **`DemoBoxView2026!`**, o la variable de entorno `BOXVIEW_DEMO_PASSWORD` si la defines **antes del primer inicio**. No es la contraseña de las cuentas Room de Android (que todavía no están sincronizadas). No compartir estas credenciales en un despliegue real.

Usuarios locales: `admin.alameda@boxview.cl` (sucursal 1), `admin.providencia@boxview.cl` (sucursal 2), `gerencia@boxview.cl` (global), `jefe.bodega@boxview.cl` (1), `jefe.providencia@boxview.cl` (2), `bodega@boxview.cl` (1) y `bodega.providencia@boxview.cl` (2).

## 2. Probar login y sesiones desde PowerShell 5.1

Mantén Spring Boot corriendo en una terminal. En otra terminal:

```powershell
$base = "http://localhost:8080"
$login = @{correo="admin.alameda@boxview.cl"; contrasena="DemoBoxView2026!"} | ConvertTo-Json
$sesion = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" -Body $login
$admin = @{Authorization="Bearer $($sesion.token)"}
$sesion | Select-Object tipo,expiraEn,usuarioId,rol,sucursalId
Invoke-RestMethod "$base/api/auth/me" -Headers $admin
Invoke-RestMethod "$base/api/solicitudes?sucursalId=1" -Headers $admin
```

**Gerencia** inicia sesión separadamente. Ya no uses cabeceras `X-Demo-*`:

```powershell
$gerLogin = @{correo="gerencia@boxview.cl"; contrasena="DemoBoxView2026!"} | ConvertTo-Json
$gerSesion = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" -Body $gerLogin
$gerencia = @{Authorization="Bearer $($gerSesion.token)"}
Invoke-RestMethod "$base/api/solicitudes/gerencia/pendientes" -Headers $gerencia
```

**Logout:**

```powershell
Invoke-RestMethod -Method Post -Uri "$base/api/auth/logout" -Headers $admin
# La misma sesión ya no sirve: debe devolver 401
Invoke-RestMethod "$base/api/auth/me" -Headers $admin
```

Un atacante no puede cambiar su rol añadiendo `X-Demo-Rol: GERENCIA`. Las decisiones de negocio siguen comprobando el rol y la sucursal contra la identidad validada.

## 3. Endpoints de autenticación

| Método | Ruta | Seguridad |
|---|---|---|
| POST | `/api/auth/login` | Pública. Correo + contraseña, retorna token y vencimiento |
| GET | `/api/auth/me` | Requiere `Authorization: Bearer <token>` |
| POST | `/api/auth/logout` | Revoca token, devuelve 204 |
| GET | `/api/estado` | Pública |
| GET/POST/PUT | `/api/solicitudes`, `/api/catalogo`, `/api/sucursales/...` | Requieren token + permisos por rol/sucursal |

No se agregó registro libre para crear usuarios administrativos: por seguridad, la provisión de usuarios reales deberá diseñarse en otra etapa. No hay recuperación de contraseña en el backend todavía.


## Paso 8. Consultas y mantenimiento del catálogo

Los productos **nuevos NO se crean directamente por `POST /api/productos`**: se reservan desde abastecimiento y aparecen al recibirlos con QR, como en Android. Este paso completa la parte de lectura, edición y baja lógica de ese mismo catálogo. No permite cambiar código ROP, QR, sucursal ni stock desde el endpoint de edición.

| Método | Ruta | Uso |
|---|---|---|
| GET | `/api/productos` | Catálogo activo, visible para cualquier usuario autenticado |
| GET | `/api/productos/{id}` | Ficha de producto activo |
| GET | `/api/productos/buscar?codigo=ROP-013` | Consultar por ROP |
| GET | `/api/productos/buscar?qr=VALOR_QR` | Consultar por código QR (query param) |
| GET | `/api/productos?incluirInactivos=true` | Fichas activas e inactivas: solo Administración de la sucursal o Gerencia (sin reservas) |
| PUT | `/api/productos/{id}` | Editar nombre, categoría y mínimo, solo Administración de la sucursal de registro |
| DELETE | `/api/productos/{id}` | **Baja lógica**, sin borrar stock ni historial, devuelve 204 |
| PUT | `/api/productos/{id}/reactivar` | Recuperar producto desactivado, solo Administración de sucursal |

Los productos desactivados no aparecen en el catálogo común, no pueden volver a solicitarse ni recibirse hasta ser reactivados. Las existencias previas permanecen en MySQL (no se borran ni se ajustan por desactivar). Las fichas **pendientes de recepción** no son gestionables por estos endpoints. Gerencia puede consultar los inactivos pero no editarlos: esa responsabilidad corresponde al administrador de la sucursal de registro.

**Compatibilidad con la base de datos del paso 7:** se añade la columna nullable `activo`. Los registros antiguos con valor `NULL` se interpretan como activos; no es necesario borrar el volumen de MySQL ni recrear los productos. `ddl-auto=update` sigue siendo solo para desarrollo; antes de publicar habrá que agregar una migración SQL controlada.

### Prueba manual de edición + baja + reactivación (PowerShell 5.1)

Con la sesión `$admin` de la sección 2 y un producto **ya recibido** (por ejemplo, `ROP-013` del paso 6):

```powershell
# Buscar producto recibido y obtener su ID real
$p = Invoke-RestMethod "$base/api/productos/buscar?codigo=ROP-013" -Headers $admin
$p | Format-List

# Actualizar únicamente nombre, categoría y stock mínimo
$actualizar = @{nombre="Polera actualizada"; categoria="Vestuario"; minimo=4} | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "$base/api/productos/$($p.id)" -Headers $admin -ContentType "application/json" -Body $actualizar

# Baja lógica: 204, el producto desaparece del catálogo común
Invoke-RestMethod -Method Delete -Uri "$base/api/productos/$($p.id)" -Headers $admin
Invoke-RestMethod "$base/api/productos?incluirInactivos=true" -Headers $admin

# Reactivar, conserva el QR, código ROP y existencias previas
Invoke-RestMethod -Method Put -Uri "$base/api/productos/$($p.id)/reactivar" -Headers $admin
Invoke-RestMethod "$base/api/catalogo" -Headers $admin
```

Si `ROP-013` no existe en esta base, busca otro código recibido. Para consultar el saldo antes y después usa `GET /api/sucursales/1/existencias`. No ejecutes la baja durante una recepción pendiente de ese producto porque una mercancía desactivada no podrá confirmarse hasta su reactivación.

## 4. Pruebas y octavo commit

```powershell
mvn clean test
```

Se mantienen las **56 pruebas** de las etapas anteriores y se agregan **11 pruebas HTTP** del catálogo. **Total esperado: 67**; comprueba `BUILD SUCCESS` antes de hacer el commit:

```powershell
git status
git add .
git commit -m "feat: gestionar catalogo de productos y bajas logicas"
git push
```

## 5. Límites y precauciones

- **Solo desarrollo local:** `application-local.properties` permite una contraseña de demostración. No desplegar el perfil `local` ni esas cuentas en producción.
- **HTTPS obligatorio** para cualquier entorno que no sea `localhost`: los tokens Bearer equivalen a la sesión de quien los posee. No registrarlos ni subirlos a Git.
- **Persistencia:** `ddl-auto=update` es temporal. Antes del despliegue, migrar con Flyway y crear usuarios mediante un proceso administrativo seguro; cambiar todas las credenciales.
- **Sin sincronización Android:** la app sigue usando Room local. Aún falta Retrofit, unificar el origen de verdad del stock y adaptar el inicio de sesión de Android.
- Aún hay módulos pendientes (traslados y existencias de tienda, recuperación de contraseña, permisos de otros roles). Esta entrega no equivale al proyecto final del EFT.

## Paso 10 — Inicio de sesión oficial Android y perfiles de tienda

Mantiene la API y lógica de negocio del paso 8. Se añaden los roles `JEFE_TIENDA` y `TRABAJADOR_TIENDA` y cuatro cuentas demo de tienda (Alameda y Providencia) con el perfil `local`. Conserva las cuentas existentes y sus contraseñas; no las sobrescribe. Los perfiles nuevos pueden usar `/api/auth/login`, `/api/auth/me` y `/api/auth/logout`; las operaciones remotas de tienda aún no migradas se rechazan con 403. Los roles anteriores conservan sus permisos y operaciones originales.

El inicializador local detecta si la columna `usuarios.rol` de MySQL es un ENUM antiguo y, si falta alguno de los nuevos roles, lo amplía antes de crear cuentas. No borra tablas ni datos. Esta adaptación es solo para el entorno local; producción requiere una migración formal. Mantén la carpeta/proyecto Docker original y su archivo `.env` para reutilizar el volumen. No ejecutar `docker compose down -v`.

### Probar en IntelliJ IDEA (raíz del backend)
```powershell
docker compose up -d mysql
docker compose ps
mvn clean test
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```
En una segunda terminal: `Invoke-RestMethod http://localhost:8080/api/estado`.

Cuentas nuevas de prueba: `tienda.alameda@boxview.cl`, `tienda.providencia@boxview.cl`, `jefe.tienda.alameda@boxview.cl`, `jefe.tienda.providencia@boxview.cl`. Contraseña: valor de `BOXVIEW_DEMO_PASSWORD`, predeterminado `DemoBoxView2026!` en el perfil local. Las cuentas preexistentes mantienen sus credenciales.

Se añadió un test HTTP que verifica las cuatro cuentas, rol, sucursal, rechazo de operaciones no migradas y revocación. Maven no está instalado en el entorno de preparación del ZIP: ejecutar la suite completa localmente antes de aprobar el paso. El paso 10 no añade todavía CRUD remoto de personal ni sincroniza las cuentas Room creadas manualmente.

## Paso 11 — Gestión de credenciales y catálogo Android

Endpoints adicionales autenticados:

- `POST /api/auth/empleados`: `{ "correo": "...", "contrasena": "...", "rol": "TRABAJADOR_TIENDA" }`. Solo administración; roles de empleado, sucursal derivada del token. No otorga Gerencia ni Administración. Un reintento con los mismos correo, rol, sucursal y contraseña de una cuenta activa no crea duplicados ni cambia credenciales existentes.
- `PUT /api/auth/empleados/estado`: `{ "correo": "...", "activo": false }`. Solo administración de la misma sucursal, sin cuentas de Administración ni Gerencia. Desactivar revoca todas las sesiones existentes. Las asignaciones operativas todavía se conservan en Android/Room.
- `PUT /api/auth/contrasena`: `{ "actual": "...", "nueva": "..." }`. Todos los roles autenticados, requiere contraseña actual, nueva diferente, mínimo 8 caracteres y máximo 72 bytes UTF-8. Revoca todas las sesiones del usuario; volver a iniciar sesión. No es recuperación de contraseña olvidada.

Los tres endpoints responden 204 al completar. Se mantienen los endpoints de catálogo del paso 8, incluida la creación mediante abastecimiento y recepción. El bloqueo de la cuenta durante login/cambio de contraseña evita emitir sesiones con credenciales antiguas tras el cambio. Las pruebas HTTP añadidas cubren cambio de clave, revocación, alta repetida, restricciones de rol/sucursal y reactivación.

Pruebas pendientes de ejecución en el equipo: `mvn clean test`; `docker compose up -d mysql`; `mvn spring-boot:run "-Dspring-boot.run.profiles=local"`. No eliminar volúmenes ni contraseñas previas. No se ha ejecutado Maven en el entorno de preparación.
