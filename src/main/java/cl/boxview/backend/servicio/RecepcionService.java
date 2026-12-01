package cl.boxview.backend.servicio;

import cl.boxview.backend.dto.*;
import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.persistencia.entidad.*;
import cl.boxview.backend.persistencia.repositorio.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Entrega y recepción. Validar, registrar y acreditar stock son operaciones distintas.
 * Todos los cambios de confirmación se realizan en una sola transacción.
 * Hasta incorporar autenticación real, solo se expondrá vía Controller con perfil local.
 */
@Service
public class RecepcionService {
    private static final int MAX_STOCK = 100_000_000;
    private final SolicitudRepository solicitudes;
    private final RecepcionRepository recepciones;
    private final ProductoRepository productos;
    private final ExistenciaRepository existencias;

    public RecepcionService(SolicitudRepository solicitudes, RecepcionRepository recepciones,
            ProductoRepository productos, ExistenciaRepository existencias) {
        this.solicitudes = solicitudes;
        this.recepciones = recepciones;
        this.productos = productos;
        this.existencias = existencias;
    }

    /** La entrega solo se programa después de la aprobación. No crea stock. */
    @Transactional
    public EntregaEstadoResponse programar(Long solicitudId, ProgramarEntregaRequest datos,
            ActorAutorizado actor) {
        rol(actor, RolOperativo.ADMIN_SUCURSAL);
        SolicitudEntity solicitud = solicitud(solicitudId);
        sucursal(actor, solicitud.getSucursalId());
        exigir(solicitud.getEstado() == EstadoSolicitud.APROBADA,
                "Solo se programan entregas aprobadas por Gerencia");
        exigir(datos != null && datos.entregaCajaId() != null && datos.entregaCajaId() > 0,
                "Indica un identificador de entrega válido");
        solicitud.setEntregaCajaId(datos.entregaCajaId());
        solicitud.setEstado(EstadoSolicitud.ENTREGA_PROGRAMADA);
        solicitudes.saveAndFlush(solicitud);
        return new EntregaEstadoResponse(solicitudId, solicitud.getEstado(), solicitud.getEntregaCajaId());
    }

    /** Operador o jefe registra la llegada física, sin agregar existencias. */
    @Transactional
    public RecepcionResumen registrarLlegada(Long solicitudId, RegistrarLlegadaRequest datos,
            ActorAutorizado actor) {
        bodega(actor);
        SolicitudEntity solicitud = solicitud(solicitudId);
        sucursal(actor, solicitud.getSucursalId());
        exigir(solicitud.getEstado() == EstadoSolicitud.ENTREGA_PROGRAMADA,
                "La entrega debe estar programada antes de registrar su llegada");
        exigir(recepciones.findBySolicitud_Id(solicitudId).isEmpty(),
                "La llegada ya está registrada para esta solicitud");
        RecepcionEntity recepcion = new RecepcionEntity(solicitud, actor.usuarioId(),
                observacion(datos == null ? null : datos.observacion()));
        return convertir(recepciones.saveAndFlush(recepcion));
    }

    /** QR vinculado solo por Jefatura de Bodega, después de la llegada física. */
    @Transactional
    public ProductoCatalogoResponse vincularQr(Long solicitudId, Long productoId,
            VincularQrRequest datos, ActorAutorizado actor) {
        rol(actor, RolOperativo.JEFE_BODEGA);
        SolicitudEntity solicitud = solicitud(solicitudId);
        sucursal(actor, solicitud.getSucursalId());
        llegadaPendiente(solicitud);
        exigir(productoId != null && productoId > 0, "Producto inválido");
        exigir(solicitud.getLineas().stream().anyMatch(l -> l.getProducto().getId().equals(productoId)),
                "El producto no pertenece a esta solicitud");
        ProductoEntity producto = productos.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
        exigir(producto.isPendienteCatalogo(),
                "Esta ruta solo vincula QR para productos nuevos pendientes de catálogo");
        exigir(producto.getSucursalRegistroId().equals(solicitud.getSucursalId()),
                "El producto está reservado para otra sucursal");
        String qr = datos == null || datos.qr() == null ? "" : datos.qr().strip();
        exigir(qr.length() >= 3 && qr.length() <= 128, "QR inválido (3 a 128 caracteres)");
        exigir(!productos.existsByQrVinculadoAndIdNot(qr, productoId),
                "El QR ya pertenece a otro producto");
        producto.setQrVinculado(qr);
        productos.saveAndFlush(producto);
        return convertirProducto(producto);
    }

    /**
     * Acredita cantidades físicas recibidas en la bodega de la solicitud, nunca en tienda.
     * Bloquea dobles recepciones y no activa un producto nuevo sin QR + cantidad real.
     */
    @Transactional
    public RecepcionResumen confirmar(Long solicitudId, ConfirmarRecepcionRequest datos,
            ActorAutorizado actor) {
        rol(actor, RolOperativo.JEFE_BODEGA);
        SolicitudEntity solicitud = solicitud(solicitudId);
        sucursal(actor, solicitud.getSucursalId());
        RecepcionEntity recepcion = llegadaPendiente(solicitud);
        exigir(datos != null && datos.lineas() != null,
                "Indica las cantidades efectivamente recibidas");
        List<LineaSolicitudEntity> lineas = solicitud.getLineas();
        exigir(!lineas.isEmpty() && datos.lineas().size() == lineas.size(),
                "Debes informar la cantidad recibida para todas las líneas");
        Map<Long, Integer> cantidades = new HashMap<>();
        for (LineaRecepcionRequest item : datos.lineas()) {
            exigir(item != null && item.lineaId() != null && item.cantidadRecibida() != null,
                    "Línea de recepción inválida");
            exigir(cantidades.putIfAbsent(item.lineaId(), item.cantidadRecibida()) == null,
                    "No se permite repetir líneas de recepción");
        }
        boolean hayUnidades = false;
        boolean completo = true;
        for (LineaSolicitudEntity linea : lineas) {
            Integer unidades = cantidades.get(linea.getId());
            exigir(unidades != null, "Una línea de la solicitud no fue informada");
            exigir(unidades >= 0 && unidades <= linea.getCantidad(),
                    "No puedes recibir una cantidad negativa o mayor a la solicitada");
            hayUnidades |= unidades > 0;
            completo &= unidades == linea.getCantidad();
            ProductoEntity producto = linea.getProducto();
            exigir(producto.isActivo(),
                    "No se puede recibir mercancía de un producto desactivado: " + producto.getCodigo());
            if (unidades > 0 && producto.isPendienteCatalogo()) {
                exigir(producto.getQrVinculado() != null && !producto.getQrVinculado().isBlank(),
                        "El producto nuevo " + producto.getCodigo() + " debe tener QR antes de recibirlo");
            }
        }
        exigir(hayUnidades, "No se puede confirmar una recepción sin unidades físicas");

        // Todas las validaciones del lote se realizaron antes de actualizar stock.
        for (LineaSolicitudEntity linea : lineas) {
            int cantidad = cantidades.get(linea.getId());
            ProductoEntity producto = linea.getProducto();
            if (cantidad > 0) {
                ExistenciaEntity saldo = existencias
                    .findByProducto_IdAndSucursalIdAndTipoUbicacionAndUbicacionId(
                            producto.getId(), solicitud.getSucursalId(), TipoUbicacion.BODEGA,
                            solicitud.getBodegaId())
                    .orElseGet(() -> new ExistenciaEntity(producto, solicitud.getSucursalId(),
                            TipoUbicacion.BODEGA, solicitud.getBodegaId(), 0));
                long nuevoSaldo = (long) saldo.getCantidad() + cantidad;
                exigir(nuevoSaldo <= MAX_STOCK, "Stock máximo excedido");
                saldo.setCantidad((int) nuevoSaldo);
                existencias.save(saldo);
                if (producto.isPendienteCatalogo()) {
                    producto.setPendienteCatalogo(false);
                    productos.save(producto);
                }
            }
            recepcion.registrarLinea(linea, cantidad);
        }
        solicitud.setEstado(completo ? EstadoSolicitud.RECIBIDA : EstadoSolicitud.CON_DIFERENCIA);
        recepcion.confirmar(actor.usuarioId(), observacion(datos.observacion()));
        // Transacción única: error de BD implica rollback de estados, productos y cantidades.
        solicitudes.saveAndFlush(solicitud);
        return convertir(recepciones.saveAndFlush(recepcion));
    }

    @Transactional(readOnly = true)
    public RecepcionResumen consultarRecepcion(Long solicitudId, ActorAutorizado actor) {
        exigir(actor != null, "Falta identidad autorizada");
        SolicitudEntity solicitud = solicitud(solicitudId);
        if (actor.rol() != RolOperativo.GERENCIA) sucursal(actor, solicitud.getSucursalId());
        RecepcionEntity rec = recepciones.findBySolicitud_Id(solicitudId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Recepción no encontrada"));
        return convertir(rec);
    }

    @Transactional(readOnly = true)
    public List<ProductoCatalogoResponse> catalogo(ActorAutorizado actor) {
        exigir(actor != null, "Falta identidad autorizada");
        return productos.findByPendienteCatalogoFalseOrderByNombreAsc().stream()
                .map(RecepcionService::convertirProducto).toList();
    }

    @Transactional(readOnly = true)
    public List<ExistenciaResponse> existenciasSucursal(Long sucursalId, ActorAutorizado actor) {
        exigir(actor != null, "Falta identidad autorizada");
        exigir(sucursalId != null && sucursalId > 0, "Sucursal inválida");
        if (actor.rol() != RolOperativo.GERENCIA) sucursal(actor, sucursalId);
        return existencias.findBySucursalIdOrderByIdAsc(sucursalId).stream()
                .map(e -> new ExistenciaResponse(e.getProducto().getId(),
                        e.getProducto().getCodigo(), e.getSucursalId(),
                        e.getTipoUbicacion(), e.getUbicacionId(), e.getCantidad())).toList();
    }

    private RecepcionEntity llegadaPendiente(SolicitudEntity solicitud) {
        exigir(solicitud.getEstado() == EstadoSolicitud.ENTREGA_PROGRAMADA,
                "La solicitud no está esperando recepción");
        RecepcionEntity recibida = recepciones.findBySolicitud_Id(solicitud.getId())
                .orElseThrow(() -> new ReglaNegocioException("Primero registra la llegada física"));
        exigir(recibida.getEstado() == EstadoRecepcion.LLEGADA_REGISTRADA,
                "La recepción ya fue confirmada");
        return recibida;
    }

    private SolicitudEntity solicitud(Long solicitudId) {
        exigir(solicitudId != null && solicitudId > 0, "ID de solicitud inválido");
        return solicitudes.findById(solicitudId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud no encontrada"));
    }

    private static ProductoCatalogoResponse convertirProducto(ProductoEntity p) {
        return new ProductoCatalogoResponse(p.getId(), p.getCodigo(), p.getNombre(),
                p.getCategoria(), p.getMinimo(), p.getQrVinculado());
    }

    private static RecepcionResumen convertir(RecepcionEntity r) {
        return new RecepcionResumen(r.getId(), r.getSolicitud().getId(), r.getEstado(),
                r.getSolicitud().getEstado(), r.getOperadorLlegadaId(), r.getConfirmadorId(),
                r.getFechaLlegada(), r.getFechaConfirmacion(), r.getObservacion(),
                r.getLineas().stream().map(l -> new RecepcionResumen.LineaConfirmada(
                        l.getLineaSolicitud().getId(), l.getLineaSolicitud().getProducto().getId(),
                        l.getCantidadRecibida())).toList());
    }

    private static String observacion(String texto) {
        if (texto == null) return "";
        String limpia = texto.strip();
        exigir(limpia.length() <= 500, "Observación demasiado extensa");
        return limpia;
    }

    private static void rol(ActorAutorizado actor, RolOperativo requerido) {
        if (actor == null || actor.rol() != requerido)
            throw new PermisoDenegadoException("Esta operación requiere el rol " + requerido);
    }

    private static void bodega(ActorAutorizado actor) {
        if (actor == null || (actor.rol() != RolOperativo.JEFE_BODEGA
                && actor.rol() != RolOperativo.OPERADOR_BODEGA))
            throw new PermisoDenegadoException("Solo Bodega puede registrar una llegada");
    }

    private static void sucursal(ActorAutorizado actor, Long sucursal) {
        if (!sucursal.equals(actor.sucursalId()))
            throw new PermisoDenegadoException("No tienes permiso sobre esta sucursal");
    }

    private static void exigir(boolean condicion, String mensaje) {
        if (!condicion) throw new ReglaNegocioException(mensaje);
    }
}
