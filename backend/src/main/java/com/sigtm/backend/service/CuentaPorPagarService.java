package com.sigtm.backend.service;

import com.sigtm.backend.dto.ComprasResponses;
import com.sigtm.backend.dto.CrearFacturaProveedorRequest;
import com.sigtm.backend.dto.ActualizarFacturaProveedorRequest;
import com.sigtm.backend.dto.RegistrarPagoProveedorRequest;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.FacturaProveedor;
import com.sigtm.backend.model.OrdenCompra;
import com.sigtm.backend.model.PagoProveedor;
import com.sigtm.backend.repository.FacturaProveedorRepository;
import com.sigtm.backend.repository.OrdenCompraRepository;
import com.sigtm.backend.repository.PagoProveedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Gestiona las facturas de proveedor y sus pagos.
 *
 * <p>Las respuestas de la API se entregan como DTOs para no serializar
 * asociaciones LAZY fuera de la transacción. El pago bloquea la factura para
 * evitar que dos cobros concurrentes calculen el mismo saldo.</p>
 */
@Service
@RequiredArgsConstructor
public class CuentaPorPagarService {

    private static final Set<String> METODOS_PAGO = Set.of("CASH", "CARD", "TRANSFER");

    private final FacturaProveedorRepository invoices;
    private final PagoProveedorRepository payments;
    private final OrdenCompraRepository orders;
    private final AuditoriaService audit;

    @Transactional(readOnly = true)
    public List<FacturaProveedor> listar() {
        return invoices.findAll();
    }

    @Transactional(readOnly = true)
    public List<ComprasResponses.FacturaProveedorResponse> listarDto() {
        return invoices.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ComprasResponses.FacturaProveedorResponse obtenerDto(Long id) {
        return toResponse(invoices.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura de proveedor no encontrada")));
    }

    @Transactional(readOnly = true)
    public List<ComprasResponses.PagoProveedorResponse> pagos(Long id) {
        if (!invoices.existsById(id)) {
            throw new ResourceNotFoundException("Factura de proveedor no encontrada");
        }
        return payments.findBySupplierInvoiceIdOrderByPaidAtDesc(id).stream()
                .map(ComprasResponses.PagoProveedorResponse::from).toList();
    }

    @Transactional
    public FacturaProveedor crear(CrearFacturaProveedorRequest request) {
        return crearEntity(request);
    }

    @Transactional
    public ComprasResponses.FacturaProveedorResponse crearDto(CrearFacturaProveedorRequest request) {
        return toResponse(crearEntity(request));
    }

    @Transactional
    public FacturaProveedor pagar(Long id, RegistrarPagoProveedorRequest request) {
        return pagarEntity(id, request);
    }

    @Transactional
    public ComprasResponses.FacturaProveedorResponse pagarDto(Long id, RegistrarPagoProveedorRequest request) {
        return toResponse(pagarEntity(id, request));
    }

    /**
     * Actualiza los datos de una cuenta por pagar pendiente o parcial.
     *
     * <p>Se permite editar facturas en estado {@code PENDIENTE} o {@code PARCIAL},
     * incluso si ya tienen pagos registrados. No se editan facturas {@code PAGADA}
     * ni {@code ANULADA}. La orden de compra asociada y los pagos no cambian.</p>
     *
     * <p>Se validan el número único, las fechas y el total. El total no puede ser
     * menor a la suma de los pagos registrados; el saldo se recalcula como
     * {@code total - pagado} y el estado se ajusta según ese saldo:
     * {@code PAGADA} si el saldo es cero, {@code PARCIAL} si hay pagos y
     * {@code PENDIENTE} en caso contrario.</p>
     *
     * @param id      identificador de la factura
     * @param request nuevos datos editables
     * @return la factura persistida con su saldo y estado recalculados
     * @throws ResourceNotFoundException si la factura no existe
     * @throws IllegalArgumentException  si la factura está pagada o anulada, el total es menor a los pagos o los datos no son válidos
     * @throws DuplicateResourceException si el número ya pertenece a otra factura
     */
    @Transactional
    public FacturaProveedor actualizar(Long id, ActualizarFacturaProveedorRequest request) {
        FacturaProveedor invoice = invoices.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura de proveedor no encontrada"));
        if (!Set.of("PENDIENTE", "PARCIAL").contains(invoice.getStatus())) {
            throw new IllegalArgumentException("Solo se pueden editar cuentas por pagar pendientes o parciales; la factura "
                    + invoice.getNumber() + " está en estado " + invoice.getStatus());
        }
        if (request == null || request.number() == null || request.number().isBlank()) {
            throw new IllegalArgumentException("El número de factura es obligatorio");
        }
        if (request.issueDate() == null || request.dueDate() == null) {
            throw new IllegalArgumentException("Las fechas de emisión y vencimiento son obligatorias");
        }
        if (request.dueDate().isBefore(request.issueDate())) {
            throw new IllegalArgumentException("La fecha de vencimiento no puede ser anterior a la emisión");
        }
        if (request.total() == null || request.total().signum() <= 0) {
            throw new IllegalArgumentException("El total de la factura debe ser mayor a cero");
        }
        String number = request.number().trim();
        invoices.findByNumber(number)
                .filter(other -> !other.getId().equals(invoice.getId()))
                .ifPresent(other -> {
                    throw new DuplicateResourceException("Número de factura de proveedor duplicado");
                });
        BigDecimal paid = payments.findBySupplierInvoiceIdOrderByPaidAtDesc(id).stream()
                .map(PagoProveedor::getAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (request.total().compareTo(paid) < 0) {
            throw new IllegalArgumentException("El total de la factura no puede ser menor a los pagos registrados");
        }
        BigDecimal balance = request.total().subtract(paid);
        invoice.setNumber(number);
        invoice.setIssueDate(request.issueDate());
        invoice.setDueDate(request.dueDate());
        invoice.setTotal(request.total());
        invoice.setBalance(balance);
        invoice.setStatus(balance.signum() == 0 ? "PAGADA" : paid.signum() > 0 ? "PARCIAL" : "PENDIENTE");
        FacturaProveedor guardada = invoices.save(invoice);
        audit.registrar("UPDATE", "FACTURA_PROVEEDOR", guardada.getId(),
                "Factura proveedor " + guardada.getNumber() + " actualizada");
        return guardada;
    }

    /** Variante DTO de {@link #actualizar(Long, ActualizarFacturaProveedorRequest)}. */
    @Transactional
    public ComprasResponses.FacturaProveedorResponse actualizarDto(Long id, ActualizarFacturaProveedorRequest request) {
        return toResponse(actualizar(id, request));
    }

    @Transactional
    public FacturaProveedor anular(Long id) {
        FacturaProveedor invoice = invoices.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura de proveedor no encontrada"));
        if ("PAGADA".equals(invoice.getStatus())) {
            throw new IllegalArgumentException("No se puede anular una factura pagada");
        }
        if (payments.existsBySupplierInvoiceId(id)) {
            throw new IllegalArgumentException("No se puede anular una factura con pagos registrados");
        }
        if ("ANULADA".equals(invoice.getStatus())) {
            throw new IllegalArgumentException("La factura ya está anulada");
        }
        invoice.setStatus("ANULADA");
        audit.registrar("UPDATE", "FACTURA_PROVEEDOR", invoice.getId(), "Factura anulada " + invoice.getNumber());
        return invoices.save(invoice);
    }

    @Transactional
    public ComprasResponses.FacturaProveedorResponse anularDto(Long id) {
        return toResponse(anular(id));
    }

    private FacturaProveedor crearEntity(CrearFacturaProveedorRequest request) {
        if (request == null || request.number() == null || request.number().isBlank()) {
            throw new IllegalArgumentException("El número de factura es obligatorio");
        }
        if (request.issueDate() == null || request.dueDate() == null) {
            throw new IllegalArgumentException("Las fechas de emisión y vencimiento son obligatorias");
        }
        if (request.total() == null || request.total().signum() <= 0) {
            throw new IllegalArgumentException("El total de la factura debe ser mayor a cero");
        }
        if (invoices.findByNumber(request.number().trim()).isPresent()) {
            throw new DuplicateResourceException("Número de factura de proveedor duplicado");
        }
        if (request.dueDate().isBefore(request.issueDate())) {
            throw new IllegalArgumentException("La fecha de vencimiento no puede ser anterior a la emisión");
        }
        OrdenCompra order = orders.findDetailedById(request.purchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Orden de compra no encontrada"));
        if (!Set.of("RECIBIDA", "PARCIAL").contains(order.getStatus())) {
            throw new IllegalArgumentException("La orden debe tener una recepción");
        }
        BigDecimal alreadyInvoiced = invoices.sumActiveTotalByPurchaseOrderId(order.getId());
        if (alreadyInvoiced == null) alreadyInvoiced = BigDecimal.ZERO;
        if (alreadyInvoiced.add(request.total()).compareTo(order.getTotal()) > 0) {
            throw new IllegalArgumentException("La facturación acumulada no puede superar el total de la orden");
        }
        FacturaProveedor invoice = FacturaProveedor.builder()
                .number(request.number().trim())
                .purchaseOrder(order)
                .issueDate(request.issueDate())
                .dueDate(request.dueDate())
                .total(request.total())
                .balance(request.total())
                .status("PENDIENTE")
                .build();
        invoice = invoices.save(invoice);
        audit.registrar("CREATE", "FACTURA_PROVEEDOR", invoice.getId(), "Factura proveedor " + invoice.getNumber());
        return invoice;
    }

    private FacturaProveedor pagarEntity(Long id, RegistrarPagoProveedorRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos del pago son obligatorios");
        }
        FacturaProveedor invoice = invoices.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura de proveedor no encontrada"));
        if (!"PENDIENTE".equals(invoice.getStatus()) && !"PARCIAL".equals(invoice.getStatus())) {
            throw new IllegalArgumentException("Solo se pueden pagar facturas pendientes o parciales");
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("El monto del pago debe ser mayor a cero");
        }
        if (request.amount().compareTo(invoice.getBalance()) > 0) {
            throw new IllegalArgumentException("El pago supera el saldo");
        }
        String method = request.method() == null ? "" : request.method().trim().toUpperCase(Locale.ROOT);
        if (!METODOS_PAGO.contains(method)) {
            throw new IllegalArgumentException("Método de pago inválido. Usa CASH, CARD o TRANSFER");
        }
        payments.save(PagoProveedor.builder()
                .supplierInvoice(invoice)
                .amount(request.amount())
                .method(method)
                .reference(request.reference())
                .paidAt(LocalDateTime.now())
                .build());
        invoice.setBalance(invoice.getBalance().subtract(request.amount()));
        invoice.setStatus(invoice.getBalance().signum() == 0 ? "PAGADA" : "PARCIAL");
        audit.registrar("UPDATE", "FACTURA_PROVEEDOR", invoice.getId(),
                "Pago " + request.amount() + " para " + invoice.getNumber());
        return invoices.save(invoice);
    }

    private ComprasResponses.FacturaProveedorResponse toResponse(FacturaProveedor invoice) {
        return ComprasResponses.FacturaProveedorResponse.from(invoice,
                payments.findBySupplierInvoiceIdOrderByPaidAtDesc(invoice.getId()));
    }
}
