# BoxView Backend — paso 3: MySQL + JPA + Repository

**Java 21 + Spring Boot 3.5.16 + Maven + MySQL 8.4.** Este ZIP es **acumulativo**:
mantiene el Controller y modelos/DTO de los pasos 1 y 2, y añade la persistencia.
**Todavía no hay servicios de negocio ni endpoints CRUD.**

## Archivos nuevos de este commit

- `persistencia/entidad/`: `ProductoEntity`, `SolicitudEntity`, `LineaSolicitudEntity`,
  `ExistenciaEntity` y `TipoUbicacion`.
- `persistencia/repositorio/`: cuatro interfaces Spring Data JPA (CRUD y búsquedas).
- `compose.yaml`: levanta **solo MySQL** en `localhost:3307` (no choca con MySQL local en 3306).
- `application.properties`: configuración de conexión MySQL; `ddl-auto=update` solo para desarrollo.
- `PersistenciaRepositoryTest`: prueba datos y relaciones con H2 en memoria.

**Importante:** los `record` del paquete `modelo/` del paso 2 son **modelos de dominio**.
Las clases `*Entity` son representaciones de base de datos. Los DTO y entidades **no
deben entregarse directamente como respuesta JSON**; más adelante crearemos Services
transaccionales y respuestas controladas.

## 1. Levantar MySQL con Docker Desktop

Asegúrate de que Docker Desktop esté abierto y funcionando. En la terminal de IntelliJ,
dentro de `boxview-backend` (donde está `pom.xml`):

```powershell
docker compose up -d mysql
docker compose ps
```

Docker descargará la imagen `mysql:8.4` la primera vez. Debe terminar en estado `healthy`.
Base: `boxview`; usuario: `boxview`; contraseña de **práctica local**: `boxview_dev`.
Puedes modificarla creando un archivo `.env` a partir de `.env.example`.
Si cambias la contraseña, debes configurarla también para Java con `DB_PASSWORD`.
Nunca subas `.env` ni contraseñas reales a Git.

> En este paso Docker no contiene Spring Boot: **MySQL corre en Docker y Java desde IntelliJ**.
> Agregaremos el contenedor del backend en otro commit.

## 2. Ejecutar el backend (ahora requiere MySQL levantado)

Ejecuta `BoxViewBackendApplication` desde IntelliJ, con JDK 21 y Maven sincronizado.
En el navegador, abre http://localhost:8080/api/estado y comprueba:

```json
{"aplicacion":"BoxView Backend","estado":"OK"}
```

En el primer inicio Hibernate generará las tablas: `productos`,
`solicitudes_abastecimiento`, `lineas_solicitud` y `existencias`. El servicio
**todavía no guarda nada mediante HTTP**; eso vendrá con los Services/Controllers.

## 3. Ejecutar tests sin Docker

```powershell
mvn clean test
```

Los **6 tests originales** siguen allí. El nuevo test JPA usa **H2 únicamente
en pruebas**, por lo que no necesitas arrancar MySQL para `mvn test`.
El objetivo es que los tests permanezcan verdes después de cada commit.

## 4. Commit de GitHub (tercero)

**No ejecutes `git init` de nuevo.** Descomprime este ZIP en otra carpeta y
copia el contenido de `boxview-backend/` sobre la carpeta del repositorio de
los pasos anteriores, **sin borrar `.git`**. Si el `git status` muestra archivos
inesperados en `target/` o `.idea/`, revisa `.gitignore`.

```powershell
git status
git add .gitignore .env.example compose.yaml pom.xml README.md src
git commit -m "feat: agregar persistencia JPA MySQL y repositorios"
git push
```

## Reglas que vamos a proteger en próximos Services

- Bodega: `PENDIENTE_ADMIN`; Administración: cotiza y envía `EN_GERENCIA`.
- El código ROP y QR físico son únicos y diferentes; un producto nuevo permanece
  `pendienteCatalogo=true` hasta su recepción válida y vinculación QR.
- Nunca incrementar stock al solo aprobar o escanear un QR; recepción confirmada
  es la que modifica existencias.
- Stock independiente por sucursal y por ubicación (BODEGA / TIENDA).
- IDs de usuario/sucursal que lleguen desde Android **no se aceptarán como prueba
  de autorización**; falta implementar autenticación y roles en el backend.
- Las transiciones de estado, cantidad, precio y QR se validarán en el Service.

## Solución de problemas

- `Communications link failure`: `docker compose ps`; verifica MySQL `healthy`,
  puerto host **3307** y que Docker Desktop está iniciado.
- `Access denied for user`: verifica contraseña de `DB_PASSWORD` y el contenido
  de `.env`; si cambiaste credenciales después de crear el volumen, MySQL
  conserva las anteriores hasta que las cambies dentro de MySQL.
- `Port 3307 is already allocated`: cambia `MYSQL_PORT` y el puerto en `DB_URL`.
- `mvn test` funciona sin MySQL: usa H2 solo durante las pruebas.
- **No uses `docker compose down -v` si tienes datos que conservar:** `-v` borra
  el volumen de MySQL. `docker compose down` conserva los datos.

## Lo próximo

Paso 4: Service + reglas de negocio con `@Transactional`. Paso 5: endpoints
CRUD, pruebas de integración, manejo de errores, autenticación/roles. Después,
Retrofit Android, Docker del backend, API externa, APK firmado y documentación.

`ddl-auto=update`, contraseñas de ejemplo y el URL local no son configuración
apta para despliegue público. Antes de publicar se usarán migraciones, secretos
y acceso controlado.
