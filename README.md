# BoxView Backend — paso 4: Service y reglas de abastecimiento

Proyecto **acumulativo** Java 21 + Spring Boot 3.5.16 + Maven. Preserva los pasos 1–3.

## Avance de esta etapa

- `AbastecimientoService`: transacciones de creación desde Bodega (`PENDIENTE_ADMIN`),
  creación cotizada desde Administración (`EN_GERENCIA`), cotización de solicitudes de
  Bodega y aprobación/rechazo por Gerencia, con consultas restringidas por sucursal.
- `CodigoRopService`: reserva de códigos `ROP-011`, `ROP-012`, ... usando un correlativo
  `IDENTITY` de base de datos. Los códigos nunca se reutilizan intencionalmente.
- `ActorAutorizado` y `RolOperativo`: información **interna** que deberá obtenerse de
  autenticación real en la siguiente integración; **no recibir estos datos como JSON**.
- DTO de cotización y decisión gerencial.
- 12 tests de reglas (`AbastecimientoServiceTest`) con H2 en memoria.
- `@Version` en la solicitud para proteger transiciones ante modificaciones simultáneas.

**Importante:** en esta etapa NO hay endpoints REST de compras, autenticación real,
programación de entrega, registro de QR, recepción ni movimiento de stock.
Un producto nuevo queda fuera de catálogo y sin existencias hasta completar su recepción
(en una etapa posterior). Las fichas pendientes se conservan incluso cuando hay rechazo,
pero no aparecen en el catálogo ni registran saldo físico.

Se mantiene `GET http://localhost:8080/api/estado` como endpoint de prueba.

## Abrir y probar

1. Copia las carpetas nuevas y los archivos del ZIP **sobre tu repositorio actual**, sin
   borrar `.git`, o abre el ZIP descomprimido como proyecto en IntelliJ.
2. Abre Docker Desktop y, en la carpeta con `pom.xml`, ejecuta:

   ```powershell
   docker compose up -d mysql
   docker compose ps
   ```

   Comprueba que MySQL esté `healthy` en el puerto local **3307**.
3. Ejecuta `BoxViewBackendApplication` desde IntelliJ (JDK 21).
   Abre http://localhost:8080/api/estado: debe responder `{"estado":"OK",...}`.
4. Ejecuta las pruebas, **sin necesidad de MySQL**:

   ```powershell
   mvn clean test
   ```

   Las pruebas usan H2 en memoria. Esperamos **23 pruebas** en total
   (1 Controller + 5 modelos + 5 Repository + 12 Service).

## Commit del paso 4

Desde el repositorio con historial de pasos anteriores:

```powershell
git status
git add src README.md
git commit -m "feat: implementar service y reglas de abastecimiento"
git push
```

**No repitas `git init` y no subas `.env` ni credenciales reales.**

## Límites actuales y próximos pasos

- El `ActorAutorizado` se usa en pruebas internas. Antes de publicar una ruta REST
  deberá obtenerse de una sesión verificada con roles y sucursal autorizada. La
  relación bodega↔sucursal deberá validarse con entidades y datos reales.
- El código ROP se genera desde la base de datos con unicidad de producto, asumiendo
  que el catálogo inicial ya fue importado antes de empezar a crear altas nuevas.
- Para una app real, migrar de `ddl-auto=update` a Flyway/Liquibase, añadir auditoría
  y manejar errores de concurrencia.
- Próximo paso: Controller CRUD/DTO respuesta + seguridad/validación de peticiones;
  después entrega, recepción, QR, stock, Android Retrofit y Docker completo.
