# BoxView Backend — paso 7: autenticación real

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

## 4. Pruebas y séptimo commit

```powershell
mvn clean test
```

Se mantienen las 47 pruebas existentes (adaptadas a token real) y se agregan 9 pruebas de login, revocación, roles, sucursales y credenciales. **Total esperado: 56**; comprueba `BUILD SUCCESS` antes de hacer el commit:

```powershell
git status
git add .
git commit -m "feat: autenticar usuarios y proteger API con Spring Security"
git push
```

## 5. Límites y precauciones

- **Solo desarrollo local:** `application-local.properties` permite una contraseña de demostración. No desplegar el perfil `local` ni esas cuentas en producción.
- **HTTPS obligatorio** para cualquier entorno que no sea `localhost`: los tokens Bearer equivalen a la sesión de quien los posee. No registrarlos ni subirlos a Git.
- **Persistencia:** `ddl-auto=update` es temporal. Antes del despliegue, migrar con Flyway y crear usuarios mediante un proceso administrativo seguro; cambiar todas las credenciales.
- **Sin sincronización Android:** la app sigue usando Room local. Aún falta Retrofit, unificar el origen de verdad del stock y adaptar el inicio de sesión de Android.
- Aún hay módulos pendientes (catálogo editable/CRUD, traslados y existencias de tienda, recuperación de contraseña, permisos de otros roles). Esta entrega no equivale al proyecto final del EFT.
