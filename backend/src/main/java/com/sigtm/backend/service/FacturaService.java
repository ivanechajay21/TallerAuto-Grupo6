package com.sigtm.backend.service;

import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.Factura;
import com.sigtm.backend.model.ItemOrdenTrabajo;
import com.sigtm.backend.model.NotaCredito;
import com.sigtm.backend.model.OrdenTrabajo;
import com.sigtm.backend.model.TipoComprobante;
import com.sigtm.backend.model.TipoDocumento;
import com.sigtm.backend.model.Usuario;
import com.sigtm.backend.repository.FacturaRepository;
import com.sigtm.backend.repository.NotaCreditoRepository;
import com.sigtm.backend.repository.OrdenTrabajoRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.security.services.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Emite y registra el cobro de los comprobantes asociados a las órdenes de trabajo.
 *
 * <p>Los importes se calculan a partir de los ítems de la orden aplicando un IGV del
 * 18 %. Cada emisión reserva un correlativo propio de la serie de factura o de
 * boleta y toda emisión, pago o nota de crédito queda registrado en la auditoría.</p>
 */
@Service
@RequiredArgsConstructor
public class FacturaService {

    private static final BigDecimal TASA_IGV = new BigDecimal("0.18");
    private static final Set<String> METODOS_PAGO = Set.of("CASH", "CARD", "TRANSFER");

    private final FacturaRepository facturaRepository;
    private final OrdenTrabajoRepository ordenTrabajoRepository;
    private final AuditoriaService auditoriaService;
    private final CorrelativoComprobanteService correlativoComprobanteService;
    private final NotaCreditoRepository notaCreditoRepository;
    private final UsuarioRepository usuarioRepository;

    /**
     * Lista todos los comprobantes emitidos, con el resumen de la orden de trabajo asociada.
     *
     * @return la colección de comprobantes en formato {@code Map}
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerTodas() {
        return facturaRepository.findAll().stream().map(this::aMapa).toList();
    }

    /**
     * Obtiene un comprobante por su identificador.
     *
     * <p>El detalle incluye las notas de crédito emitidas para el comprobante bajo la
     * clave {@code creditNotes}, sin alterar el resto de claves existentes.</p>
     *
     * @param id identificador del comprobante
     * @return el comprobante solicitado en formato {@code Map}
     * @throws ResourceNotFoundException si el comprobante no existe
     */
    @Transactional(readOnly = true)
    public Map<String, Object> obtenerPorId(Long id) {
        Factura factura = facturaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada"));
        Map<String, Object> detalle = aMapa(factura);
        detalle.put("creditNotes", notasDe(factura.getId()));
        return detalle;
    }

    /**
     * Emite una factura para una orden de trabajo.
     *
     * <p>Se conserva esta sobrecarga para los clientes antiguos que no envían el
     * tipo de comprobante.</p>
     *
     * @param workOrderId identificador de la orden de trabajo
     * @return la factura emitida en formato {@code Map}
     */
    @Transactional
    public Map<String, Object> generarFactura(Long workOrderId) {
        return generarFactura(workOrderId, TipoComprobante.FACTURA);
    }

    /**
     * Emite una factura o una boleta para una orden de trabajo.
     *
     * <p>Solo pueden facturarse órdenes en estado {@code FINALIZADO} o
     * {@code ENTREGADO}, con al menos un ítem y una sola vez por orden. La factura
     * exige que el cliente tenga RUC; la boleta admite DNI o RUC. El número se
     * forma con la serie del tipo elegido y un correlativo secuencial por año.</p>
     *
     * @param workOrderId      identificador de la orden de trabajo
     * @param tipoComprobante  factura o boleta; si es {@code null}, se asume factura
     * @return el comprobante emitido en formato {@code Map}
     */
    @Transactional
    public Map<String, Object> generarFactura(Long workOrderId, TipoComprobante tipoComprobante) {
        TipoComprobante tipo = tipoComprobante != null ? tipoComprobante : TipoComprobante.FACTURA;

        OrdenTrabajo workOrder = ordenTrabajoRepository.findById(workOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Orden de trabajo no encontrada"));

        if (!"FINALIZADO".equals(workOrder.getStatus()) && !"ENTREGADO".equals(workOrder.getStatus())) {
            throw new IllegalArgumentException("La orden debe estar FINALIZADO o ENTREGADO para facturar");
        }

        if (facturaRepository.findByWorkOrderId(workOrderId).isPresent()) {
            throw new DuplicateResourceException("Esta orden ya tiene una factura emitida");
        }

        List<ItemOrdenTrabajo> items = workOrder.getItems();
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La orden no tiene ítems para facturar");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        for (ItemOrdenTrabajo item : items) {
            if (item.getPrice() == null || item.getPrice().signum() < 0) {
                throw new IllegalArgumentException("El precio de los ítems no puede ser negativo");
            }
            if (item.getQuantity() == null || item.getQuantity() < 1) {
                throw new IllegalArgumentException("La cantidad de los ítems debe ser mayor a cero");
            }
            subtotal = subtotal.add(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        if (subtotal.signum() <= 0) {
            throw new IllegalArgumentException("El importe de la orden debe ser mayor a cero");
        }

        String documento = normalizarDocumento(workOrder);
        TipoDocumento tipoDocumento = tipoDocumento(documento);
        validarDocumento(tipo, tipoDocumento);

        BigDecimal taxAmount = subtotal.multiply(TASA_IGV).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        LocalDateTime issueDate = LocalDateTime.now();
        long correlativo = correlativoComprobanteService.siguiente(tipo, issueDate.getYear());
        String invoiceNumber = String.format(Locale.ROOT, "%s-%08d", tipo.getSerie(), correlativo);

        Factura factura = Factura.builder()
                .invoiceNumber(invoiceNumber)
                .documentType(tipo)
                .series(tipo.getSerie())
                .correlative(correlativo)
                .customerDocumentType(tipoDocumento)
                .issueDate(issueDate)
                .workOrder(workOrder)
                .subtotal(subtotal.setScale(2, RoundingMode.HALF_UP))
                .taxAmount(taxAmount)
                .totalAmount(totalAmount)
                .status("PENDING")
                .build();

        Factura guardada;
        try {
            guardada = facturaRepository.save(factura);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("La orden ya tiene un comprobante emitido o el correlativo ya fue usado");
        }

        auditoriaService.registrar("CREATE", "FACTURA", guardada.getId(),
                "Emisión de " + tipo.getEtiqueta().toLowerCase(Locale.ROOT) + " " + guardada.getInvoiceNumber()
                        + " para la orden " + workOrder.getOrderNumber()
                        + " (total S/ " + guardada.getTotalAmount() + ")");
        return aMapa(guardada);
    }

    /**
     * Registra el pago de un comprobante pendiente.
     *
     * <p>Solo se puede pagar un comprobante en estado {@code PENDING}. El método
     * de pago debe ser {@code CASH}, {@code CARD} o {@code TRANSFER}. El cobro se
     * registra en la auditoría con la acción {@code PAYMENT}.</p>
     *
     * @param id            identificador del comprobante
     * @param paymentMethod método de pago empleado
     * @return el comprobante pagado en formato {@code Map}
     */
    @Transactional
    public Map<String, Object> pagarFactura(Long id, String paymentMethod) {
        Factura factura = facturaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada"));

        if (!"PENDING".equals(factura.getStatus())) {
            throw new IllegalArgumentException("Solo se puede pagar un comprobante pendiente");
        }

        String metodo = paymentMethod != null ? paymentMethod.trim().toUpperCase(Locale.ROOT) : "";
        if (!METODOS_PAGO.contains(metodo)) {
            throw new IllegalArgumentException("Método de pago inválido. Usa CASH, CARD o TRANSFER");
        }

        factura.setStatus("PAID");
        factura.setPaymentMethod(metodo);
        Factura guardada = facturaRepository.save(factura);
        auditoriaService.registrar("PAYMENT", "FACTURA", guardada.getId(),
                "Pago de " + etiqueta(guardada) + " " + guardada.getInvoiceNumber() + " por " + metodo
                        + " (total S/ " + guardada.getTotalAmount() + ")");
        return aMapa(guardada);
    }

    /**
     * Anula un comprobante pendiente.
     *
     * <p>Un comprobante pagado no se anula por esta vía: debe emitirse una nota de
     * crédito con {@link #emitirNotaCredito(Long, String)}.</p>
     */
    @Transactional
    public Map<String, Object> anularFactura(Long id) {
        Factura factura = facturaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada"));
        if ("PAID".equals(factura.getStatus())) {
            throw new IllegalArgumentException("No se puede anular un comprobante pagado");
        }
        if ("CANCELLED".equals(factura.getStatus())) {
            throw new IllegalArgumentException("El comprobante ya está anulado");
        }
        factura.setStatus("CANCELLED");
        Factura guardada = facturaRepository.save(factura);
        auditoriaService.registrar("UPDATE", "FACTURA", guardada.getId(),
                "Anulación de " + etiqueta(guardada) + " " + guardada.getInvoiceNumber());
        return aMapa(guardada);
    }

    /**
     * Emite una nota de crédito que anula un comprobante ya pagado.
     *
     * <p>Solo se admite sobre comprobantes en estado {@code PAID}. El importe de la
     * nota es el total del comprobante y su emisión deja el comprobante en estado
     * {@code CANCELLED}. Un comprobante pendiente debe anularse con el flujo normal y
     * uno ya anulado con nota no admite una segunda nota. No se revierte stock porque
     * el comprobante no mueve inventario.</p>
     *
     * @param id     identificador del comprobante pagado
     * @param reason motivo de la anulación
     * @return la nota de crédito emitida en formato {@code Map}
     * @throws ResourceNotFoundException si el comprobante no existe
     * @throws IllegalArgumentException  si el estado del comprobante no permite la nota
     */
    @Transactional
    public Map<String, Object> emitirNotaCredito(Long id, String reason) {
        Factura factura = facturaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada"));

        if ("PENDING".equals(factura.getStatus())) {
            throw new IllegalArgumentException(
                    "No se puede emitir una nota de crédito de un comprobante pendiente; usa Anular");
        }
        if ("CANCELLED".equals(factura.getStatus())) {
            if (!notaCreditoRepository.findByInvoiceIdOrderByIssuedAtDesc(id).isEmpty()) {
                throw new IllegalArgumentException("El comprobante ya tiene una nota de crédito emitida");
            }
            throw new IllegalArgumentException("El comprobante ya está anulado");
        }
        if (!"PAID".equals(factura.getStatus())) {
            throw new IllegalArgumentException("Solo se puede emitir una nota de crédito sobre un comprobante pagado");
        }

        String motivo = reason != null ? reason.trim() : "";
        if (motivo.isEmpty()) {
            throw new IllegalArgumentException("El motivo de la nota de crédito es obligatorio");
        }
        if (motivo.length() > 500) {
            throw new IllegalArgumentException("El motivo no puede superar los 500 caracteres");
        }

        BigDecimal importe = factura.getTotalAmount() != null ? factura.getTotalAmount() : BigDecimal.ZERO;
        NotaCredito nota = NotaCredito.builder()
                .number("NC-" + factura.getInvoiceNumber())
                .invoice(factura)
                .reason(motivo)
                .amount(importe)
                .issuedAt(LocalDateTime.now())
                .issuedBy(usuarioActual())
                .status("EMITIDA")
                .build();
        NotaCredito guardada = notaCreditoRepository.save(nota);

        factura.setStatus("CANCELLED");
        facturaRepository.save(factura);

        auditoriaService.registrar("CREATE", "NOTA_CREDITO", guardada.getId(),
                "Emisión de nota de crédito " + guardada.getNumber() + " para " + etiqueta(factura)
                        + " " + factura.getInvoiceNumber() + " (total S/ " + guardada.getAmount() + "): " + motivo);
        auditoriaService.registrar("UPDATE", "FACTURA", factura.getId(),
                "Anulación de " + etiqueta(factura) + " " + factura.getInvoiceNumber()
                        + " mediante nota de crédito " + guardada.getNumber());
        return aMapaNota(guardada);
    }

    /**
     * Lista las notas de crédito emitidas para un comprobante.
     *
     * @param invoiceId identificador del comprobante
     * @return las notas de crédito de la más reciente a la más antigua
     * @throws ResourceNotFoundException si el comprobante no existe
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> obtenerNotasCredito(Long invoiceId) {
        if (!facturaRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("Factura no encontrada");
        }
        return notasDe(invoiceId);
    }

    private List<Map<String, Object>> notasDe(Long invoiceId) {
        return notaCreditoRepository.findByInvoiceIdOrderByIssuedAtDesc(invoiceId).stream()
                .map(this::aMapaNota)
                .toList();
    }

    private Map<String, Object> aMapaNota(NotaCredito nota) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", nota.getId());
        m.put("number", nota.getNumber());
        m.put("invoiceId", nota.getInvoice() != null ? nota.getInvoice().getId() : null);
        m.put("invoiceNumber", nota.getInvoice() != null ? nota.getInvoice().getInvoiceNumber() : null);
        m.put("reason", nota.getReason());
        m.put("amount", nota.getAmount());
        m.put("issuedAt", nota.getIssuedAt() != null
                ? nota.getIssuedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null);
        m.put("issuedBy", nota.getIssuedBy() != null ? nota.getIssuedBy().getUsername() : null);
        m.put("status", nota.getStatus());
        return m;
    }

    /**
     * Resuelve el usuario autenticado desde el contexto de seguridad.
     *
     * @return el usuario actual o {@code null} si no hay una sesión autenticada
     */
    private Usuario usuarioActual() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserDetailsImpl principal) {
            return usuarioRepository.findById(principal.getId()).orElse(null);
        }
        return null;
    }

    private String normalizarDocumento(OrdenTrabajo workOrder) {
        if (workOrder.getCustomer() == null
                || workOrder.getCustomer().getDocumentNumber() == null
                || workOrder.getCustomer().getDocumentNumber().isBlank()) {
            throw new IllegalArgumentException("El cliente de la orden no tiene documento de identidad");
        }
        String documento = workOrder.getCustomer().getDocumentNumber().replaceAll("\\D", "");
        if (documento.isBlank()) {
            throw new IllegalArgumentException("El documento del cliente no es válido");
        }
        return documento;
    }

    private TipoDocumento tipoDocumento(String documento) {
        return switch (documento.length()) {
            case 8 -> TipoDocumento.DNI;
            case 11 -> TipoDocumento.RUC;
            default -> TipoDocumento.OTRO;
        };
    }

    private void validarDocumento(TipoComprobante tipo, TipoDocumento tipoDocumento) {
        if (tipo == TipoComprobante.FACTURA && tipoDocumento != TipoDocumento.RUC) {
            throw new IllegalArgumentException("Para emitir una factura el cliente debe tener RUC de 11 dígitos");
        }
        if (tipo == TipoComprobante.BOLETA && tipoDocumento == TipoDocumento.OTRO) {
            throw new IllegalArgumentException("Para emitir una boleta el cliente debe tener DNI de 8 dígitos o RUC de 11 dígitos");
        }
    }

    private String etiqueta(Factura factura) {
        return factura.getDocumentType() == TipoComprobante.BOLETA ? "boleta" : "factura";
    }

    private Map<String, Object> aMapa(Factura factura) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", factura.getId());
        m.put("invoiceNumber", factura.getInvoiceNumber());
        m.put("documentType", factura.getDocumentType() != null ? factura.getDocumentType().name() : null);
        m.put("documentTypeLabel", factura.getDocumentType() != null ? factura.getDocumentType().getEtiqueta() : null);
        m.put("series", factura.getSeries());
        m.put("correlative", factura.getCorrelative());
        m.put("customerDocumentType", factura.getCustomerDocumentType() != null
                ? factura.getCustomerDocumentType().name() : null);
        m.put("issueDate", factura.getIssueDate() != null
                ? factura.getIssueDate().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null);
        m.put("subtotal", factura.getSubtotal());
        m.put("taxAmount", factura.getTaxAmount());
        m.put("totalAmount", factura.getTotalAmount());
        m.put("status", factura.getStatus());
        m.put("paymentMethod", factura.getPaymentMethod());

        OrdenTrabajo ot = factura.getWorkOrder();
        if (ot != null) {
            Map<String, Object> datosOrden = new HashMap<>();
            datosOrden.put("id", ot.getId());
            datosOrden.put("orderNumber", ot.getOrderNumber());
            if (ot.getCustomer() != null) {
                m.put("customer", ot.getCustomer().getFirstName() + " " + ot.getCustomer().getLastName());
                m.put("documentNumber", ot.getCustomer().getDocumentNumber());
                m.put("customerPhone", ot.getCustomer().getPhone());
            }
            if (ot.getVehicle() != null) {
                m.put("vehicle", ot.getVehicle().getPlate() + " · " + ot.getVehicle().getBrand() + " " + ot.getVehicle().getModel());
                m.put("vehiclePlate", ot.getVehicle().getPlate());
                m.put("vehicleBrand", ot.getVehicle().getBrand());
                m.put("vehicleModel", ot.getVehicle().getModel());
                m.put("vehicleYear", ot.getVehicle().getYear());
            }
            m.put("items", itemsDe(ot));
            m.put("workOrder", datosOrden);
        }
        return m;
    }

    private List<Map<String, Object>> itemsDe(OrdenTrabajo orden) {
        List<Map<String, Object>> lineas = new ArrayList<>();
        if (orden.getItems() == null) {
            return lineas;
        }
        for (ItemOrdenTrabajo item : orden.getItems()) {
            BigDecimal precio = item.getPrice() != null ? item.getPrice() : BigDecimal.ZERO;
            int cantidad = item.getQuantity() != null ? item.getQuantity() : 1;
            Map<String, Object> linea = new LinkedHashMap<>();
            linea.put("id", item.getId());
            linea.put("description", descripcionItem(item));
            linea.put("quantity", cantidad);
            linea.put("unitPrice", precio);
            linea.put("lineTotal", precio.multiply(BigDecimal.valueOf(cantidad)));
            lineas.add(linea);
        }
        return lineas;
    }

    private String descripcionItem(ItemOrdenTrabajo item) {
        if (item.getDescription() != null && !item.getDescription().isBlank()) {
            return item.getDescription();
        }
        if (item.getServiceCatalog() != null && item.getServiceCatalog().getName() != null) {
            return item.getServiceCatalog().getName();
        }
        if (item.getProduct() != null && item.getProduct().getName() != null) {
            return item.getProduct().getName();
        }
        return "Servicio de taller";
    }
}
