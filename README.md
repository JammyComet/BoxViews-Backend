# BoxView Backend — paso 2: modelos y DTO

Backend independiente de Android. **Java 21 + Spring Boot 3.5.16 + Maven**.
Esta entrega incluye **todo el paso 1** y agrega solo la representación de los datos
para el abastecimiento. No crea todavía una API de compras ni una base de datos.

## Ya funciona

- `GET /api/estado` — devuelve `{"aplicacion":"BoxView Backend","estado":"OK"}`.
- Prueba del controlador de estado.
- **Modelos Java**: `Producto`, `SolicitudAbastecimiento`, `LineaSolicitud`,
  `OrigenSolicitud`, `EstadoSolicitud`.
- **DTO de entrada** (estructuras para futuros endpoints):
  `CrearSolicitudRequest`, `LineaSolicitudRequest`, `NuevoProductoRequest`.
- Pruebas JUnit de modelos y transformación a JSON.

## Mismos conceptos de BoxView Android

- **Origen BODEGA**: crea una solicitud sin precio; Administración después informa
  proveedor/precio y la remite a Gerencia.
- **Origen ADMINISTRACION**: puede solicitar un producto existente o nuevo y
  añadir proveedor y precio unitario en el mismo formulario; pasa a Gerencia.
- Estados: `PENDIENTE_ADMIN` → `EN_GERENCIA` → `APROBADA` / `RECHAZADA`;
  si se aprueba, `ENTREGA_PROGRAMADA` → `RECIBIDA` / `CON_DIFERENCIA`.
- Producto nuevo: se reserva el **código ROP**, pero `pendienteCatalogo=true`
  hasta vincular un **QR distinto del código ROP** y confirmar recepción física.
- Las sucursales conservan sus identificadores; **no** se comparte stock entre sucursales.
- Todos los precios de compra son enteros en **pesos chilenos (CLP)**.

**Importante:** estos modelos **no son entidades JPA todavía**. En el paso 3 agregaremos
persistencia, entidades JPA, Repository, MySQL y Docker Compose. No hemos
implementado validaciones finales de roles/negocio ni autenticación: esos campos
NO se deben confiar al usuario sin controles en el Service y seguridad.

## Abrir y probar

1. Abrir la carpeta `boxview-backend` (la que contiene `pom.xml`) en IntelliJ IDEA.
2. Usar JDK 21 y esperar la sincronización de Maven.
3. Ejecutar `BoxViewBackendApplication`.
4. Probar http://localhost:8080/api/estado (debe seguir devolviendo `OK`).
5. Ejecutar todas las pruebas JUnit, o en terminal: `mvn test`.

## Segundo commit sugerido

**Si ya subiste el paso 1 a GitHub, NO hagas `git init` otra vez ni elimines la carpeta `.git`.**
Descomprime este ZIP en otra carpeta. Copia el contenido de su `boxview-backend/`
sobre tu proyecto original (combinando carpetas y sustituyendo el README cuando
pregunte). El ZIP no contiene `.git`; tu historial local debe permanecer intacto.

En la terminal de IntelliJ, dentro de tu repositorio existente:

```powershell
git status
git add README.md src/main/java/cl/boxview/backend/modelo src/main/java/cl/boxview/backend/dto src/test/java/cl/boxview/backend/modelo
git commit -m "feat: agregar modelos y DTO de abastecimiento"
git push
```

Verifica que `pom.xml`, `EstadoController` y el endpoint `/api/estado` permanezcan iguales.

## Todavía pendiente

Paso 3: entidades JPA, Repository, MySQL y Docker Compose. Después: Service,
Controller CRUD real, pruebas completas, seguridad, Retrofit Android, API externa
pública, APK firmado y documentación de entrega.
