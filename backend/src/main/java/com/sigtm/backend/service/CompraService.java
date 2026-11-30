package com.sigtm.backend.service;

import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.dto.CrearOrdenCompraRequest;
import com.sigtm.backend.dto.RecepcionarCompraRequest;
import com.sigtm.backend.dto.DevolverCompraRequest;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.*;
import com.sigtm.backend.repository.OrdenCompraRepository;
import com.sigtm.backend.repository.HistorialOrdenCompraRepository;
import com.sigtm.backend.repository.DevolucionCompraRepository;
import com.sigtm.backend.repository.NivelAprobacionCompraRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.RecepcionCompraRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.security.services.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Emite órdenes de compra y registra recepciones que incrementan el inventario. */
@Service
@RequiredArgsConstructor
public class CompraService {
    private final OrdenCompraRepository ordenCompraRepository;
    private final RecepcionCompraRepository recepcionCompraRepository;
    private final ProveedorService proveedorService;
    private final ProductoRepository productoRepository;
    private final ProductoService productoService;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final HistorialOrdenCompraRepository orderHistory;
    private final DevolucionCompraRepository returns;
    private final NivelAprobacionCompraRepository approvalLevels;
    private final ContratoProveedorService contracts;

    @Transactional(readOnly = true)
    public List<OrdenCompra> listar() {
        return ordenCompraRepository.findAllByOrderByIssueDateDescIdDesc();
    }

    @Transactional(readOnly = true)
    public OrdenCompra obtener(Long id) {
        return ordenCompraRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden de compra no encontrada"));
    }

    @Transactional
    public OrdenCompra crear(CrearOrdenCompraRequest request) {
        return crearDocumento(request, "OC-", "PENDIENTE_APROBACION");
    }

    @Transactional public OrdenCompra crearDesdeSolicitud(Long supplierId, List<DetalleSolicitudCompra> items, String notes) {
        return crear(new CrearOrdenCompraRequest(supplierId, null, notes, items.stream().map(i -> new CrearOrdenCompraRequest.Item(i.getProduct().getId(), i.getQuantity(), i.getProduct().getPurchasePrice())).toList()));
    }

    @Transactional
    public OrdenCompra crearCotizacion(CrearOrdenCompraRequest request) {
        return crearDocumento(request, "COT-", "COTIZACION");
    }

    private OrdenCompra crearDocumento(CrearOrdenCompraRequest request, String prefix, String status) {
        Proveedor proveedor = proveedorActivo(request.supplierId());
        OrdenCompra orden = OrdenCompra.builder()
                .code(prefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .supplier(proveedor).status(status).issueDate(LocalDate.now())
                .expectedDate(request.expectedDate()).notes(limpiar(request.notes()))
                .total(BigDecimal.ZERO).build();
        BigDecimal total = reemplazarLineas(orden, request.items());

        if ("PENDIENTE_APROBACION".equals(status)) {
            total = totalConContrato(proveedor, total);
            orden.setStatus(requiereAprobacion(total) ? "PENDIENTE_APROBACION" : "PENDIENTE");
        }

        orden.setTotal(total);
        OrdenCompra guardada = ordenCompraRepository.save(orden);
        evento(guardada, "EMISION", null, guardada.getStatus(), "Documento emitido");
        auditoriaService.registrar("CREATE", "ORDEN_COMPRA", guardada.getId(),
                "Orden " + guardada.getCode() + " emitida para " + proveedor.getBusinessName());
        return obtener(guardada.getId());
    }

    /**
     * Edita una cotización vigente o una orden de compra pendiente de aprobación.
     *
     * <p>Solo se permite mientras el documento no haya sido aceptado, aprobado ni
     * tenga recepciones. Se conservan el código, el estado, la fecha de emisión y
     * los historiales; se reemplazan el proveedor, la fecha esperada, las notas y
     * las líneas de producto, y se recalcula el total.</p>
     *
     * <p>Para una {@code COTIZACION} el total es la suma de sus líneas, igual que
     * al crearla, y el estado se mantiene. Para una orden {@code PENDIENTE_APROBACION}
     * se aplican además las reglas del contrato vigente del proveedor.</p>
     *
     * @param id      identificador del documento
     * @param request nuevos datos del documento y sus líneas
     * @return el documento actualizado tal como lo devuelve el detalle
     * @throws IllegalArgumentException si el estado no permite editar el documento
     */
    @Transactional
    public OrdenCompra actualizarOrden(Long id, CrearOrdenCompraRequest request) {
        OrdenCompra orden = obtener(id);
        boolean cotizacion = "COTIZACION".equals(orden.getStatus());
        if (!cotizacion && !"PENDIENTE_APROBACION".equals(orden.getStatus())) {
            throw new IllegalArgumentException(
                    "Solo se pueden editar cotizaciones vigentes u órdenes pendientes de aprobación");
        }
        Proveedor proveedor = proveedorActivo(request.supplierId());
        orden.setSupplier(proveedor);
        orden.setExpectedDate(request.expectedDate());
        orden.setNotes(limpiar(request.notes()));
        BigDecimal total = reemplazarLineas(orden, request.items());
        if (!cotizacion) {
            total = totalConContrato(proveedor, total);
        }
        orden.setTotal(total);
        OrdenCompra guardada = ordenCompraRepository.save(orden);
        evento(guardada, "ACTUALIZACION", guardada.getStatus(), guardada.getStatus(),
                (cotizacion ? "Cotización editada con " : "Orden editada con ")
                        + guardada.getItems().size() + " línea(s)");
        auditoriaService.registrar("UPDATE", cotizacion ? "COTIZACION" : "ORDEN_COMPRA", guardada.getId(),
                (cotizacion ? "Cotización actualizada: " : "Orden de compra actualizada: ") + guardada.getCode());
        return obtener(guardada.getId());
    }

    /**
     * Anula una cotización que aún no ha sido aceptada.
     *
     * <p>La operación es idempotente: si la cotización ya está anulada se devuelve
     * sin registrar un nuevo evento ni auditoría.</p>
     *
     * @param id identificador de la cotización
     * @return la cotización anulada
     */
    @Transactional
    public OrdenCompra anularCotizacion(Long id) {
        OrdenCompra cotizacion = obtener(id);
        if ("ANULADA".equals(cotizacion.getStatus())) {
            return cotizacion;
        }
        if (!"COTIZACION".equals(cotizacion.getStatus())) {
            throw new IllegalArgumentException("Solo se puede anular una cotización vigente");
        }
        cotizacion.setStatus("ANULADA");
        evento(cotizacion, "ANULACION", "COTIZACION", "ANULADA", "Cotización anulada");
        OrdenCompra guardada = ordenCompraRepository.save(cotizacion);
        auditoriaService.registrar("UPDATE", "COTIZACION", guardada.getId(),
                "Cotización anulada: " + guardada.getCode());
        return obtener(guardada.getId());
    }

    /**
     * Obtiene y valida que el proveedor exista y esté activo.
     */
    private Proveedor proveedorActivo(Long supplierId) {
        Proveedor proveedor = proveedorService.obtener(supplierId);
        if (!Boolean.TRUE.equals(proveedor.getActive())) {
            throw new IllegalArgumentException("No se puede comprar a un proveedor inactivo");
        }
        return proveedor;
    }

    /**
     * Reemplaza las líneas de la orden validando productos, cantidades y costos.
     *
     * @return el subtotal de las nuevas líneas
     */
    private BigDecimal reemplazarLineas(OrdenCompra orden, List<CrearOrdenCompraRequest.Item> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La orden debe tener al menos un producto");
        }
        Set<Long> productIds = new HashSet<>();
        List<DetalleOrdenCompra> nuevasLineas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (CrearOrdenCompraRequest.Item linea : items) {
            if (linea == null || linea.productId() == null) {
                throw new IllegalArgumentException("El producto es obligatorio");
            }
            if (linea.quantity() == null || linea.quantity() <= 0) {
                throw new IllegalArgumentException("La cantidad debe ser mayor a cero");
            }
            if (linea.unitCost() == null || linea.unitCost().signum() < 0) {
                throw new IllegalArgumentException("El costo no puede ser negativo");
            }
            if (!productIds.add(linea.productId())) {
                throw new IllegalArgumentException("Un producto solo puede aparecer una vez en la orden");
            }
            Producto producto = productoRepository.findById(linea.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + linea.productId()));
            if (!Boolean.TRUE.equals(producto.getActive())) {
                throw new IllegalArgumentException("No se puede comprar un producto inactivo: " + producto.getName());
            }
            nuevasLineas.add(DetalleOrdenCompra.builder().purchaseOrder(orden).product(producto)
                    .requestedQuantity(linea.quantity()).receivedQuantity(0).returnedQuantity(0).unitCost(linea.unitCost()).build());
            total = total.add(linea.unitCost().multiply(BigDecimal.valueOf(linea.quantity())));
        }
        orden.getItems().clear();
        orden.getItems().addAll(nuevasLineas);
        return total;
    }

    /**
     * Aplica la compra mínima y el descuento del contrato vigente del proveedor.
     */
    private BigDecimal totalConContrato(Proveedor proveedor, BigDecimal total) {
        ContratoProveedor contrato = contracts.vigente(proveedor.getId(), LocalDate.now()).orElse(null);
        if (contrato == null) {
            return total;
        }
        if (contrato.getMinimumPurchase() != null
                && total.compareTo(contrato.getMinimumPurchase()) < 0) {
            throw new IllegalArgumentException("La orden no alcanza la compra mínima del contrato "
                    + contrato.getCode());
        }
        if (contrato.getDiscountPercentage() != null
                && contrato.getDiscountPercentage().signum() > 0) {
            return total.multiply(BigDecimal.ONE.subtract(
                            contrato.getDiscountPercentage().divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP)))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        return total;
    }

    @Transactional
    public RecepcionCompra recepcionar(Long orderId, RecepcionarCompraRequest request) {
        OrdenCompra orden = obtener(orderId);
        if (!Set.of("PENDIENTE", "PARCIAL").contains(orden.getStatus())) {
            throw new IllegalArgumentException("Solo se pueden recibir órdenes pendientes o parciales");
        }
        Usuario usuario = usuarioActual();
        if (usuario == null) throw new IllegalStateException("No se pudo identificar al usuario autenticado");
        Map<Long, DetalleOrdenCompra> lineas = new HashMap<>();
        orden.getItems().forEach(item -> lineas.put(item.getId(), item));
        Set<Long> recibidas = new HashSet<>();
        RecepcionCompra recepcion = RecepcionCompra.builder()
                .receiptNumber("RC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .purchaseOrder(orden).receivedAt(LocalDateTime.now()).receivedBy(usuario)
                .notes(limpiar(request.notes())).build();
        for (RecepcionarCompraRequest.Item linea : request.items()) {
            if (!recibidas.add(linea.purchaseItemId())) {
                throw new IllegalArgumentException("Una línea no puede recibirse más de una vez en la misma recepción");
            }
            DetalleOrdenCompra detalle = lineas.get(linea.purchaseItemId());
            if (detalle == null) throw new IllegalArgumentException("El detalle no pertenece a la orden de compra");
            int pendiente = detalle.getRequestedQuantity() - detalle.getReceivedQuantity();
            if (linea.quantity() > pendiente) {
                throw new IllegalArgumentException("La cantidad recibida supera el pendiente para " + detalle.getProduct().getName());
            }
            productoService.registrarEntradaCompra(detalle.getProduct().getId(), linea.quantity(), detalle.getUnitCost(),
                    "Compra " + orden.getCode() + " / " + recepcion.getReceiptNumber());
            detalle.setReceivedQuantity(detalle.getReceivedQuantity() + linea.quantity());
            recepcion.getItems().add(DetalleRecepcionCompra.builder().receipt(recepcion).purchaseItem(detalle)
                    .product(detalle.getProduct()).quantity(linea.quantity()).unitCost(detalle.getUnitCost()).build());
        }
        String estadoAnterior = orden.getStatus();
        orden.setStatus(orden.getItems().stream().allMatch(i -> i.getReceivedQuantity() >= i.getRequestedQuantity())
                ? "RECIBIDA" : "PARCIAL");
        ordenCompraRepository.save(orden);
        RecepcionCompra guardada = recepcionCompraRepository.save(recepcion);
        evento(orden, "RECEPCION", estadoAnterior, orden.getStatus(), "Recepción " + guardada.getReceiptNumber());
        auditoriaService.registrar("CREATE", "RECEPCION_COMPRA", guardada.getId(),
                "Recepción " + guardada.getReceiptNumber() + " para " + orden.getCode());
        return guardada;
    }

    @Transactional(readOnly = true)
    public List<RecepcionCompra> listarRecepciones(Long orderId) {
        obtener(orderId);
        return recepcionCompraRepository.findByPurchaseOrderIdOrderByReceivedAtDesc(orderId);
    }

    /**
     * Anula una orden de compra y revierte el stock neto recibido cuando ya hubo recepciones.
     *
     * <p>Se permite anular órdenes en estado {@code PENDIENTE}, {@code PENDIENTE_APROBACION},
     * {@code PARCIAL} o {@code RECIBIDA}. Para las dos últimas se calcula el neto recibido de
     * cada línea ({@code receivedQuantity - returnedQuantity}) y, si es mayor a cero, se registra
     * una salida de inventario con la referencia de la anulación. Las cantidades de trazabilidad
     * ({@code receivedQuantity} y {@code returnedQuantity}) no se modifican: se conserva el
     * histórico de recepciones y devoluciones.</p>
     *
     * <p>Las cotizaciones ({@code COTIZACION}) y las órdenes rechazadas ({@code RECHAZADA}) no se
     * anulan por esta vía; tampoco una orden ya {@code ANULADA}.</p>
     *
     * @param id identificador de la orden de compra
     * @return la orden anulada
     * @throws IllegalArgumentException si el estado no permite la anulación
     */
    @Transactional
    public OrdenCompra anular(Long id) {
        OrdenCompra orden = obtener(id);
        String estadoAnterior = orden.getStatus();
        if ("ANULADA".equals(estadoAnterior)) {
            throw new IllegalArgumentException("La orden de compra ya está anulada");
        }
        if (!Set.of("PENDIENTE", "PENDIENTE_APROBACION", "PARCIAL", "RECIBIDA").contains(estadoAnterior)) {
            throw new IllegalArgumentException("Solo se puede anular una orden pendiente, parcial o recibida");
        }
        boolean revierteStock = "PARCIAL".equals(estadoAnterior) || "RECIBIDA".equals(estadoAnterior);
        if (revierteStock) {
            revertirStockRecibido(orden);
        }
        orden.setStatus("ANULADA");
        evento(orden, "ANULACION", estadoAnterior, "ANULADA",
                revierteStock ? "Orden anulada con reversión de stock" : "Orden anulada sin recepción");
        OrdenCompra guardada = ordenCompraRepository.save(orden);
        auditoriaService.registrar("UPDATE", "ORDEN_COMPRA", guardada.getId(), "Orden anulada: " + guardada.getCode());
        return guardada;
    }

    /**
     * Descuenta del inventario el stock neto recibido de una orden con recepciones.
     *
     * <p>Por cada línea se registra una salida únicamente por
     * {@code receivedQuantity - returnedQuantity}; lo solicitado y aún no recibido no afecta el
     * inventario. Las cantidades del detalle se mantienen intactas para conservar la trazabilidad.</p>
     *
     * @param orden orden que se está anulando
     */
    private void revertirStockRecibido(OrdenCompra orden) {
        for (DetalleOrdenCompra detalle : orden.getItems()) {
            int recibido = detalle.getReceivedQuantity() == null ? 0 : detalle.getReceivedQuantity();
            int devuelto = detalle.getReturnedQuantity() == null ? 0 : detalle.getReturnedQuantity();
            int netoRecibido = recibido - devuelto;
            if (netoRecibido > 0) {
                productoService.registrarSalidaDevolucionCompra(detalle.getProduct().getId(), netoRecibido,
                        detalle.getUnitCost(), "Anulación " + orden.getCode());
            }
        }
    }

    @Transactional
    public OrdenCompra aceptarCotizacion(Long id) {
        OrdenCompra cotizacion = obtener(id);
        if (!"COTIZACION".equals(cotizacion.getStatus())) throw new IllegalArgumentException("El documento no es una cotización vigente");
        String nuevoEstado = requiereAprobacion(cotizacion.getTotal())
                ? "PENDIENTE_APROBACION" : "PENDIENTE";
        cotizacion.setStatus(nuevoEstado);
        evento(cotizacion, "COTIZACION_ACEPTADA", "COTIZACION", nuevoEstado, "Oferta seleccionada");
        auditoriaService.registrar("UPDATE", "COTIZACION", cotizacion.getId(), "Cotización aceptada: " + cotizacion.getCode());
        return ordenCompraRepository.save(cotizacion);
    }

    @Transactional
    public OrdenCompra devolver(Long id, DevolverCompraRequest request) {
        OrdenCompra orden = obtener(id);
        if (!Set.of("RECIBIDA", "PARCIAL").contains(orden.getStatus())) {
            throw new IllegalArgumentException("Solo se pueden devolver productos de órdenes recibidas o parciales");
        }
        Map<Long, DetalleOrdenCompra> lineas = new HashMap<>(); orden.getItems().forEach(i -> lineas.put(i.getId(), i));
        DevolucionCompra devolucion = DevolucionCompra.builder().number("DC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT)).purchaseOrder(orden).returnedAt(LocalDateTime.now()).reason(request.reason() == null || request.reason().isBlank() ? "Devolución a proveedor" : request.reason().trim()).build();
        for (DevolverCompraRequest.Item item : request.items()) {
            DetalleOrdenCompra detalle = lineas.get(item.purchaseItemId());
            if (detalle == null || item.quantity() > detalle.getReceivedQuantity() - detalle.getReturnedQuantity()) throw new IllegalArgumentException("La devolución supera la cantidad disponible");
            productoService.registrarSalidaDevolucionCompra(detalle.getProduct().getId(), item.quantity(), detalle.getUnitCost(), "Devolución " + orden.getCode());
            detalle.setReturnedQuantity(detalle.getReturnedQuantity() + item.quantity());
            devolucion.getItems().add(DetalleDevolucionCompra.builder().returnDocument(devolucion).purchaseItem(detalle).product(detalle.getProduct()).quantity(item.quantity()).unitCost(detalle.getUnitCost()).build());
        }
        returns.save(devolucion);
        auditoriaService.registrar("CREATE", "DEVOLUCION_COMPRA", orden.getId(), "Devolución registrada para " + orden.getCode());
        return ordenCompraRepository.save(orden);
    }

    @Transactional(readOnly = true)
    public List<DevolucionCompra> devoluciones(Long id) { obtener(id); return returns.findByPurchaseOrderIdOrderByReturnedAtDesc(id); }

    @Transactional(readOnly = true)
    public List<ComprasResponses.DevolucionCompraResponse> devolucionesDto(Long id) {
        return devoluciones(id).stream().map(ComprasResponses.DevolucionCompraResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<HistorialOrdenCompra> historial(Long id) {
        obtener(id);
        return orderHistory.findByPurchaseOrderIdOrderByOccurredAtDesc(id);
    }

    private void evento(OrdenCompra order, String type, String before, String after, String details) {
        orderHistory.save(HistorialOrdenCompra.builder().purchaseOrder(order).eventType(type)
                .previousStatus(before).newStatus(after).occurredAt(LocalDateTime.now()).details(details).build());
    }

    private boolean requiereAprobacion(BigDecimal total) {
        return approvalLevels.findByActiveTrueOrderByLevelAsc().stream().anyMatch(level ->
                level.getAmountFrom() != null
                        && total.compareTo(level.getAmountFrom()) >= 0
                        && (level.getAmountTo() == null || total.compareTo(level.getAmountTo()) <= 0));
    }

    private String limpiar(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private Usuario usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserDetailsImpl principal
                ? usuarioRepository.findById(principal.getId()).orElse(null) : null;
    }
}
