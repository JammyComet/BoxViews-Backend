# BoxView Backend — paso 6: llegada, QR y recepción

Proyecto acumulativo de **Java 21 + Spring Boot 3.5.16 + Maven**, MySQL 8.4 y Docker Compose. Incluye todo lo implementado y probado en los pasos 1–5. Esta etapa añade el proceso posterior a la aprobación: **programación de entrega, llegada física, vinculación QR, confirmación de cantidades, catálogo activo y existencias por bodega**.

## Qué hace esta etapa

- **Administración** programa una entrega únicamente si Gerencia ya la aprobó. La programación no crea stock.
- **Operador de Bodega** (o Jefe) registra la llegada de la mercancía. La llegada tampoco crea stock.
- **Jefe de Bodega** vincula un QR único a cada producto nuevo pendiente, después de su llegada física.
- **Jefe de Bodega** confirma las cantidades realmente recibidas. El backend rechaza cantidades negativas, mayores a las solicitadas, líneas omitidas, confirmaciones sin unidades y productos nuevos sin QR.
- Al confirmar, se acredita stock en **la bodega y sucursal de la solicitud**, nunca automáticamente en Tienda. Un producto nuevo se activa en catálogo solo si tuvo **cantidad recibida mayor a cero** y QR vinculado.
- Cantidad total recibida = `RECIBIDA`; cantidad parcial = `CON_DIFERENCIA`. No se permite confirmar dos veces una recepción.
- Las recepciones y cantidades quedan registradas en tablas propias. Se añadió versión optimista para gestionar modificaciones concurrentes sobre un saldo.
- `GET /api/catalogo` muestra solo productos activos; `GET /api/sucursales/{id}/existencias` muestra saldos físicos separados por ubicación.

El backend **todavía no tiene autenticación real**, no está conectado a Android y no tiene todo el CRUD del sistema (usuarios, catálogo editable, traslados a tienda, etc.). Los endpoints de negocio se habilitan **solo con perfil `local`** y cabeceras `X-Demo-*` manipulables, limitados a `127.0.0.1`. **Jamás desplegar el perfil `local` en Internet.** La seguridad definitiva llegará antes de conectar Retrofit.

## 1. Preparación

Copia los archivos de este ZIP sobre **el repositorio Git existente** `boxview-backend`, sin borrar `.git`. No vuelvas a ejecutar `git init`. Detén el backend anterior antes de arrancar esta versión.

```powershell
docker compose up -d mysql
docker compose ps
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

MySQL escucha en `localhost:3307` y el backend, en `http://localhost:8080`. Prueba el estado en <http://localhost:8080/api/estado>.

## 2. Nuevas rutas HTTP (perfil local)

| Método | Ruta | Rol de demostración |
|---|---|---|
| `PUT` | `/api/solicitudes/{id}/programacion` | `ADMIN_SUCURSAL` |
| `POST` | `/api/solicitudes/{id}/llegada` | `OPERADOR_BODEGA` o `JEFE_BODEGA` |
| `PUT` | `/api/solicitudes/{id}/productos/{productoId}/qr` | `JEFE_BODEGA` |
| `POST` | `/api/solicitudes/{id}/recepcion` | `JEFE_BODEGA` |
| `GET` | `/api/solicitudes/{id}/recepcion` | Personal autorizado de sucursal o Gerencia |
| `GET` | `/api/catalogo` | Identidad local simulada |
| `GET` | `/api/sucursales/{sucursalId}/existencias` | Personal de la sucursal o Gerencia |

**Se conservan los seis endpoints anteriores** de creación, cotización, revisión y consultas.

## 3. Ejemplo completo en PowerShell 5.1

Abre **otra terminal** mientras Spring Boot permanece ejecutándose con `local`. Usa un nombre de producto diferente si repites la prueba.

```powershell
$base = "http://localhost:8080/api/solicitudes"
$admin = @{ "X-Demo-Usuario"="20"; "X-Demo-Rol"="ADMIN_SUCURSAL"; "X-Demo-Sucursal"="1" }
$gerencia = @{ "X-Demo-Usuario"="30"; "X-Demo-Rol"="GERENCIA" }
$operador = @{ "X-Demo-Usuario"="11"; "X-Demo-Rol"="OPERADOR_BODEGA"; "X-Demo-Sucursal"="1" }
$jefe = @{ "X-Demo-Usuario"="10"; "X-Demo-Rol"="JEFE_BODEGA"; "X-Demo-Sucursal"="1" }
$nombre = "Polera Demo Paso6 $(Get-Random)"

$datos = @{
  sucursalId=1; bodegaId=1; origen="ADMINISTRACION"
  motivo="Reponer mercaderia de la sucursal"
  proveedorCotizado="Textil Central"
  lineas=@(@{nuevoProducto=@{nombre=$nombre; categoria="Poleras"; minimo=2}; cantidad=5; precioUnitarioCotizado=9990})
} | ConvertTo-Json -Depth 8

$nueva = Invoke-RestMethod -Method Post -Uri $base -Headers $admin -ContentType "application/json" -Body $datos
$id = $nueva.id
$lineaId = $nueva.lineas[0].id
$productoId = $nueva.lineas[0].productoId

# Gerencia aprueba; todavía no hay stock
Invoke-RestMethod -Method Put -Uri "$base/$id/decision" -Headers $gerencia -ContentType "application/json" -Body '{"decision":"APROBAR","observacion":"Compra autorizada"}'

# Administración programa la entrega
Invoke-RestMethod -Method Put -Uri "$base/$id/programacion" -Headers $admin -ContentType "application/json" -Body '{"entregaCajaId":777}'

# Operador registra llegada física: sigue sin haber stock
Invoke-RestMethod -Method Post -Uri "$base/$id/llegada" -Headers $operador -ContentType "application/json" -Body '{"observacion":"Llegada registrada"}'

# Jefe de Bodega vincula QR único
$qr = "QR-DEMO-$(Get-Random)"
$qrJson = @{qr=$qr} | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "$base/$id/productos/$productoId/qr" -Headers $jefe -ContentType "application/json" -Body $qrJson

# Jefe confirma 5 unidades físicas
$recepcion = @{ lineas=@(@{lineaId=$lineaId; cantidadRecibida=5}); observacion="Recibidas sin diferencia" } | ConvertTo-Json -Depth 5
Invoke-RestMethod -Method Post -Uri "$base/$id/recepcion" -Headers $jefe -ContentType "application/json" -Body $recepcion

# Revisa ficha activada y saldo de Bodega
Invoke-RestMethod -Uri "http://localhost:8080/api/catalogo" -Headers $admin
Invoke-RestMethod -Uri "http://localhost:8080/api/sucursales/1/existencias" -Headers $admin
```

Deberías ver `RECIBIDA`, producto activo en catálogo y saldo **5 unidades** en `BODEGA` de sucursal 1. Si repites `POST /recepcion` con el mismo ID, deberá rechazarse y **no volver a sumar stock**. Si recibes solo 3 de 5, deberá resultar `CON_DIFERENCIA` y stock 3.

## 4. Pruebas y sexto commit

```powershell
mvn clean test
```

Los tests utilizan **H2 en memoria** y no requieren Docker. Esta etapa añade **14 pruebas HTTP de recepción** a las **33 anteriores**: el proyecto contiene **47 pruebas** en total. No consideres la etapa cerrada hasta ver `BUILD SUCCESS` en IntelliJ.

```powershell
git status
git add src README.md
git commit -m "feat: registrar llegadas QR y recepciones con stock por bodega"
git push
```

`compose.yaml` y `pom.xml` no requieren cambios en este paso. **Nunca subas `.env` reales, credenciales personales ni bases de datos locales al repositorio público.**

## Siguientes etapas

Seguridad real (usuarios, roles, sesiones y sucursales), CRUD de catálogo y otras operaciones necesarias, sincronización Android con Retrofit, pruebas integradas con MySQL, Dockerización del backend y preparación de la defensa.
