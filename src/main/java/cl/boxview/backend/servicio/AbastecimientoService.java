package cl.boxview.backend.servicio;

import cl.boxview.backend.dto.CotizarSolicitudRequest;
import cl.boxview.backend.dto.CrearSolicitudRequest;
import cl.boxview.backend.dto.DecisionGerenciaRequest;
import cl.boxview.backend.dto.LineaSolicitudRequest;
import cl.boxview.backend.dto.NuevoProductoRequest;
import cl.boxview.backend.dto.PrecioLineaRequest;
import cl.boxview.backend.modelo.EstadoSolicitud;
import cl.boxview.backend.modelo.LineaSolicitud;
import cl.boxview.backend.modelo.OrigenSolicitud;
import cl.boxview.backend.modelo.SolicitudAbastecimiento;
import cl.boxview.backend.persistencia.entidad.LineaSolicitudEntity;
import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import cl.boxview.backend.persistencia.entidad.SolicitudEntity;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import cl.boxview.backend.persistencia.repositorio.SolicitudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Creación, cotización y evaluación transaccional de solicitudes de abastecimiento. */
@Service
public class AbastecimientoService {
    private static final int CANTIDAD_MAXIMA = 100_000;
    private static final long PRECIO_MAXIMO = 1_000_000_000L;
    private static final long TOTAL_MAXIMO = 1_000_000_000_000L;

    private final SolicitudRepository solicitudes;
    private final ProductoRepository productos;
    private final CodigoRopService codigosRop;

    public AbastecimientoService(SolicitudRepository solicitudes, ProductoRepository productos,
                                  CodigoRopService codigosRop) {
        this.solicitudes = solicitudes;
        this.productos = productos;
        this.codigosRop = codigosRop;
    }

    /** Bodega: pendiente de cotización. Administración: cotizada y en Gerencia. */
    @Transactional
    public SolicitudAbastecimiento crear(CrearSolicitudRequest datos, ActorAutorizado actor) {
        exigir(datos != null, "La solicitud es obligatoria");
        exigir(actor != null, "Falta la identidad autenticada");
        exigir(datos.sucursalId() != null && datos.sucursalId() > 0,
                "Selecciona una sucursal válida");
        exigir(datos.bodegaId() != null && datos.bodegaId() > 0,
                "Selecciona una bodega válida");
        exigirPermiso(datos.sucursalId().equals(actor.sucursalId()),
                "No puedes solicitar para otra sucursal");
        exigir(datos.origen() != null, "Indica el origen de la solicitud");
        if (datos.origen() == OrigenSolicitud.BODEGA) {
            exigirPermiso(actor.rol() == RolOperativo.JEFE_BODEGA,
                    "Solo Jefatura de Bodega puede crear solicitudes de Bodega");
            exigir(datos.proveedorCotizado() == null || datos.proveedorCotizado().isBlank(),
                    "Bodega no puede registrar proveedor ni precios");
        } else {
            exigirPermiso(actor.rol() == RolOperativo.ADMIN_SUCURSAL,
                    "Solo Administración puede crear solicitudes cotizadas");
        }
        String motivo = texto(datos.motivo(), "motivo", 5, 300);
        exigir(!datos.lineas().isEmpty() && datos.lineas().size() <= 100,
                "La solicitud debe contener entre 1 y 100 líneas");

        String proveedor = datos.origen() == OrigenSolicitud.ADMINISTRACION
                ? texto(datos.proveedorCotizado(), "proveedor", 3, 100)
                : null;
        long montoTotal = 0L;
        Set<Long> existentes = new HashSet<>();
        Set<String> nombresNuevos = new HashSet<>();
        for (LineaSolicitudRequest linea : datos.lineas()) {
            exigir(linea != null, "No se permiten líneas vacías");
            validarLinea(linea);
            if (linea.productoId() != null) {
                exigir(existentes.add(linea.productoId()),
                        "El mismo producto aparece dos veces en la solicitud");
            } else {
                String nombre = texto(linea.nuevoProducto().nombre(), "nombre", 3, 160);
                exigir(nombresNuevos.add(nombre.toLowerCase(java.util.Locale.ROOT)),
                        "El nuevo producto está repetido en la solicitud");
            }
            if (datos.origen() == OrigenSolicitud.BODEGA) {
                exigir(linea.precioUnitarioCotizado() == null,
                        "Bodega no debe indicar precios unitarios");
            } else {
                montoTotal = agregarMonto(montoTotal, linea.cantidad(), linea.precioUnitarioCotizado());
            }
        }

        EstadoSolicitud estado = datos.origen() == OrigenSolicitud.BODEGA
                ? EstadoSolicitud.PENDIENTE_ADMIN : EstadoSolicitud.EN_GERENCIA;
        SolicitudEntity solicitud = new SolicitudEntity(datos.sucursalId(), datos.bodegaId(),
                actor.usuarioId(), datos.origen(), motivo, estado);
        solicitud.setProveedorCotizado(proveedor);

        for (LineaSolicitudRequest linea : datos.lineas()) {
            ProductoEntity producto = linea.productoId() != null
                    ? existenteActivo(linea.productoId())
                    : registrarProductoPendiente(linea.nuevoProducto(), datos.sucursalId());
            solicitud.agregarLinea(producto, linea.cantidad(), linea.precioUnitarioCotizado());
        }
        return convertir(solicitudes.saveAndFlush(solicitud));
    }

    /** Solo Administración cotiza solicitudes creadas por Bodega y las envía a Gerencia. */
    @Transactional
    public SolicitudAbastecimiento cotizar(Long solicitudId, CotizarSolicitudRequest datos,
                                           ActorAutorizado actor) {
        exigirPermiso(actor != null && actor.rol() == RolOperativo.ADMIN_SUCURSAL,
                "La cotización requiere Administración");
        exigir(datos != null, "La cotización es obligatoria");
        SolicitudEntity solicitud = obtener(solicitudId);
        exigirPermiso(solicitud.getSucursalId().equals(actor.sucursalId()),
                "No tienes permiso sobre esta sucursal");
        exigir(solicitud.getOrigen() == OrigenSolicitud.BODEGA
                        && solicitud.getEstado() == EstadoSolicitud.PENDIENTE_ADMIN,
                "Solo pueden cotizarse solicitudes de Bodega pendientes de Administración");
        String proveedor = texto(datos.proveedorCotizado(), "proveedor", 3, 100);
        List<LineaSolicitudEntity> lineas = solicitud.getLineas();
        exigir(datos.precios().size() == lineas.size(), "Debes cotizar todas las líneas");
        Map<Long, Long> precios;
        try {
            precios = datos.precios().stream().collect(Collectors.toMap(
                    PrecioLineaRequest::lineaId, PrecioLineaRequest::precioUnitarioCotizado));
        } catch (RuntimeException ex) {
            throw new ReglaNegocioException("Los precios no pueden contener líneas nulas o repetidas");
        }
        long total = 0L;
        for (LineaSolicitudEntity linea : lineas) {
            exigir(precios.containsKey(linea.getId()), "Cotización contiene líneas desconocidas");
            total = agregarMonto(total, linea.getCantidad(), precios.get(linea.getId()));
        }
        solicitud.setProveedorCotizado(proveedor);
        for (LineaSolicitudEntity linea : lineas) {
            linea.setPrecioUnitarioCotizado(precios.get(linea.getId()));
        }
        solicitud.setEstado(EstadoSolicitud.EN_GERENCIA);
        return convertir(solicitudes.saveAndFlush(solicitud));
    }

    /** La aprobación no genera stock ni activa fichas pendientes de catálogo. */
    @Transactional
    public SolicitudAbastecimiento decidir(Long solicitudId, DecisionGerenciaRequest datos,
                                           ActorAutorizado actor) {
        exigirPermiso(actor != null && actor.rol() == RolOperativo.GERENCIA,
                "Solo Gerencia puede aprobar o rechazar");
        exigir(datos != null && datos.decision() != null, "Indica una decisión válida");
        SolicitudEntity solicitud = obtener(solicitudId);
        exigir(solicitud.getEstado() == EstadoSolicitud.EN_GERENCIA,
                "Solo se puede evaluar una solicitud en revisión de Gerencia");
        if (datos.decision() == DecisionGerenciaRequest.Decision.RECHAZAR) {
            solicitud.setObservacion(texto(datos.observacion(), "motivo del rechazo", 5, 300));
            solicitud.setEstado(EstadoSolicitud.RECHAZADA);
        } else {
            solicitud.setObservacion(datos.observacion() == null ? ""
                    : textoOpcional(datos.observacion(), 300));
            solicitud.setEstado(EstadoSolicitud.APROBADA);
        }
        return convertir(solicitudes.saveAndFlush(solicitud));
    }

    @Transactional(readOnly = true)
    public SolicitudAbastecimiento consultar(Long solicitudId, ActorAutorizado actor) {
        exigir(actor != null, "Falta identidad autenticada");
        SolicitudEntity solicitud = obtener(solicitudId);
        exigirPermiso(actor.rol() == RolOperativo.GERENCIA
                        || solicitud.getSucursalId().equals(actor.sucursalId()),
                "No puedes consultar solicitudes de otra sucursal");
        return convertir(solicitud);
    }

    @Transactional(readOnly = true)
    public List<cl.boxview.backend.dto.ProductoSolicitudResponse> productosSolicitud(Long id, ActorAutorizado actor) {
        SolicitudAbastecimiento s = consultar(id, actor);
        return s.lineas().stream().map(l -> productos.findById(l.productoId()).orElseThrow())
            .map(p -> new cl.boxview.backend.dto.ProductoSolicitudResponse(p.getId(), p.getCodigo(), p.getNombre(), p.getCategoria(), p.getMinimo(), p.getQrVinculado(), p.isPendienteCatalogo())).toList();
    }

    @Transactional(readOnly = true)
    public List<SolicitudAbastecimiento> listarSucursal(Long sucursalId, ActorAutorizado actor) {
        exigir(actor != null, "Falta identidad autenticada");
        exigir(sucursalId != null && sucursalId > 0, "Sucursal no válida");
        exigirPermiso(actor.rol() == RolOperativo.GERENCIA || sucursalId.equals(actor.sucursalId()),
                "No puedes consultar otra sucursal");
        return solicitudes.findBySucursalIdOrderByIdDesc(sucursalId).stream().map(AbastecimientoService::convertir).toList();
    }

    @Transactional(readOnly = true)
    public List<SolicitudAbastecimiento> todasGerencia(ActorAutorizado actor) {
        exigirPermiso(actor != null && actor.rol() == RolOperativo.GERENCIA, "Solo Gerencia puede consultar todas las sucursales");
        return solicitudes.findAllByOrderByIdDesc().stream().map(AbastecimientoService::convertir).toList();
    }

    @Transactional(readOnly = true)
    public List<SolicitudAbastecimiento> pendientesGerencia(ActorAutorizado actor) {
        exigirPermiso(actor != null && actor.rol() == RolOperativo.GERENCIA,
                "Solo Gerencia puede consultar esta bandeja");
        return solicitudes.findByEstadoOrderByIdDesc(EstadoSolicitud.EN_GERENCIA)
                .stream().map(AbastecimientoService::convertir).toList();
    }

    private ProductoEntity existenteActivo(Long id) {
        ProductoEntity producto = productos.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto inexistente: " + id));
        exigir(!producto.isPendienteCatalogo(),
                "Un producto reservado no puede volver a solicitarse como existente");
        exigir(producto.isActivo(), "No se puede solicitar un producto desactivado");
        return producto;
    }

    private ProductoEntity registrarProductoPendiente(NuevoProductoRequest nuevo, Long sucursalId) {
        String nombre = texto(nuevo.nombre(), "nombre", 3, 160);
        String categoria = texto(nuevo.categoria(), "categoría", 2, 100);
        exigir(nuevo.minimo() != null && nuevo.minimo() >= 0 && nuevo.minimo() <= CANTIDAD_MAXIMA,
                "Mínimo del catálogo inválido");
        exigir(!productos.existsBySucursalRegistroIdAndNombreIgnoreCase(sucursalId, nombre),
                "Ya existe un producto con ese nombre en esta sucursal");
        // Se reserva una ficha; no hay stock y sigue oculta del catálogo.
        return productos.save(new ProductoEntity(codigosRop.reservar(), nombre,
                categoria, nuevo.minimo(), sucursalId));
    }

    private static void validarLinea(LineaSolicitudRequest linea) {
        exigir((linea.productoId() == null) != (linea.nuevoProducto() == null),
                "Indica un producto existente o uno nuevo, no ambos");
        exigir(linea.productoId() == null || linea.productoId() > 0,
                "ID de producto inválido");
        exigir(linea.cantidad() != null && linea.cantidad() >= 1
                && linea.cantidad() <= CANTIDAD_MAXIMA, "Cantidad fuera de rango");
    }

    private static long agregarMonto(long acumulado, int cantidad, Long precio) {
        exigir(precio != null && precio >= 1 && precio <= PRECIO_MAXIMO,
                "Precio unitario inválido");
        // Con los límites indicados no hay overflow, pero mantenemos operaciones exactas.
        long total;
        try {
            total = Math.addExact(acumulado, Math.multiplyExact(cantidad, precio));
        } catch (ArithmeticException ex) {
            throw new ReglaNegocioException("Total de cotización fuera de rango");
        }
        exigir(total <= TOTAL_MAXIMO, "La cotización excede el monto máximo permitido");
        return total;
    }

    private SolicitudEntity obtener(Long solicitudId) {
        exigir(solicitudId != null && solicitudId > 0, "Identificador de solicitud inválido");
        return solicitudes.findById(solicitudId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud no encontrada"));
    }

    private static SolicitudAbastecimiento convertir(SolicitudEntity entity) {
        List<LineaSolicitud> lineas = entity.getLineas().stream()
                .map(l -> new LineaSolicitud(l.getId(), entity.getId(), l.getProducto().getId(),
                        l.getCantidad(), l.getPrecioUnitarioCotizado())).toList();
        return new SolicitudAbastecimiento(entity.getId(), entity.getSucursalId(), entity.getBodegaId(),
                entity.getSolicitanteId(), entity.getOrigen(), entity.getMotivo(),
                entity.getEstado(), entity.getProveedorCotizado(), entity.getObservacion(),
                entity.getEntregaCajaId(), lineas);
    }

    private static String texto(String valor, String nombre, int min, int max) {
        String limpio = valor == null ? "" : valor.strip();
        exigir(limpio.length() >= min && limpio.length() <= max,
                "El campo " + nombre + " debe tener entre " + min + " y " + max + " caracteres");
        return limpio;
    }

    private static String textoOpcional(String valor, int max) {
        String limpio = valor.strip();
        exigir(limpio.length() <= max, "La observación es demasiado larga");
        return limpio;
    }

    private static void exigirPermiso(boolean condicion, String mensaje) {
        if (!condicion) throw new PermisoDenegadoException(mensaje);
    }

    private static void exigir(boolean condicion, String mensaje) {
        if (!condicion) throw new ReglaNegocioException(mensaje);
    }
}
