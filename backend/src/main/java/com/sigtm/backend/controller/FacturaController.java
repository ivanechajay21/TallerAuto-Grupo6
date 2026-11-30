package com.sigtm.backend.controller;

import com.sigtm.backend.dto.EmitirNotaCreditoRequest;
import com.sigtm.backend.dto.GenerarFacturaRequest;
import com.sigtm.backend.model.TipoComprobante;
import com.sigtm.backend.service.FacturaPdfService;
import com.sigtm.backend.service.FacturaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Endpoints de emisión y cobro de comprobantes.
 *
 * <p>Los comprobantes se generan a partir de una orden de trabajo ya finalizada y solo
 * existe uno por orden. El acceso se controla con los permisos del módulo
 * {@code FACTURAS} ({@code FACTURAS:VER}, {@code FACTURAS:CREAR},
 * {@code FACTURAS:APROBAR} para el cobro y {@code FACTURAS:ELIMINAR} para anular o
 * emitir una nota de crédito).</p>
 */
@RestController
@RequestMapping("/api/facturas")
@RequiredArgsConstructor
public class FacturaController {

    private final FacturaService facturaService;
    private final FacturaPdfService facturaPdfService;

    // Acceso por permiso del módulo FACTURAS.
    /**
     * Lista todas las facturas emitidas.
     *
     * <p>Exige {@code FACTURAS:VER}. Cada elemento incluye importes, estado y los
     * datos de la orden de trabajo, el cliente y el vehículo de origen.</p>
     *
     * @return la lista de facturas (200)
     */
    @GetMapping
    @PreAuthorize("hasAuthority('FACTURAS:VER')")
    public ResponseEntity<List<Map<String, Object>>> obtenerTodas() {
        return ResponseEntity.ok(facturaService.obtenerTodas());
    }

    /**
     * Devuelve el detalle de una factura.
     *
     * <p>Exige {@code FACTURAS:VER}. Un identificador inexistente se traduce en 404
     * con el mensaje de recurso no encontrado.</p>
     *
     * @param id identificador de la factura
     * @return el mapa con los datos de la factura, su orden, cliente y vehículo (200)
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FACTURAS:VER')")
    public ResponseEntity<Map<String, Object>> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(facturaService.obtenerPorId(id));
    }

    /**
     * Genera una factura o una boleta a partir de una orden de trabajo.
     *
     * <p>Exige {@code FACTURAS:CREAR}. La orden debe existir y estar en estado
     * {@code FINALIZADO} o {@code ENTREGADO}, tener al menos un ítem y admitir un
     * solo comprobante. La factura exige RUC del cliente; la boleta admite DNI o
     * RUC. El importe se calcula sumando los ítems y aplicando un IGV del 18 %.</p>
     *
     * @param workOrderId identificador de la orden de trabajo a facturar
     * @param request     tipo de comprobante; si no se envía, se asume factura
     * @return el comprobante emitido (200)
     */
    @PostMapping("/orden-trabajo/{workOrderId}")
    @PreAuthorize("hasAuthority('FACTURAS:CREAR')")
    public ResponseEntity<Map<String, Object>> generarFactura(
            @PathVariable Long workOrderId,
            @Valid @RequestBody(required = false) GenerarFacturaRequest request) {
        TipoComprobante tipo = request != null && request.tipoComprobante() != null
                ? request.tipoComprobante()
                : TipoComprobante.FACTURA;
        return ResponseEntity.ok(facturaService.generarFactura(workOrderId, tipo));
    }

    /**
     * Registra el pago de una factura.
     *
     * <p>Exige {@code FACTURAS:APROBAR}. El medio de pago es obligatorio y debe ser
     * {@code CASH}, {@code CARD} o {@code TRANSFER}; solo se puede pagar un comprobante
     * en estado {@code PENDING} y el cobro queda auditado. Un identificador inexistente
     * se traduce en 404 y un parámetro faltante en 400.</p>
     *
     * @param id            identificador de la factura
     * @param paymentMethod medio de pago utilizado
     * @return la factura con el pago registrado (200)
     */
    @PatchMapping("/{id}/pagar")
    @PreAuthorize("hasAuthority('FACTURAS:APROBAR')")
    public ResponseEntity<Map<String, Object>> pagarFactura(
            @PathVariable Long id,
            @RequestParam String paymentMethod) {
        return ResponseEntity.ok(facturaService.pagarFactura(id, paymentMethod));
    }

    @PatchMapping("/{id}/anular")
    @PreAuthorize("hasAuthority('FACTURAS:ELIMINAR')")
    public ResponseEntity<Map<String, Object>> anularFactura(@PathVariable Long id) {
        return ResponseEntity.ok(facturaService.anularFactura(id));
    }

    /**
     * Emite una nota de crédito para anular un comprobante pagado.
     *
     * <p>Exige {@code FACTURAS:ELIMINAR}. Solo se admite sobre un comprobante en
     * estado {@code PAID}; el motivo es obligatorio y la nota conserva el importe
     * total del comprobante. Al emitirla, el comprobante pasa a {@code CANCELLED}
     * y tanto la nota como la anulación quedan auditadas.</p>
     *
     * @param id      identificador del comprobante pagado
     * @param request motivo de la anulación
     * @return la nota de crédito emitida (200)
     */
    @PostMapping("/{id}/nota-credito")
    @PreAuthorize("hasAuthority('FACTURAS:ELIMINAR')")
    public ResponseEntity<Map<String, Object>> emitirNotaCredito(
            @PathVariable Long id,
            @Valid @RequestBody EmitirNotaCreditoRequest request) {
        return ResponseEntity.ok(facturaService.emitirNotaCredito(id, request.reason()));
    }

    /**
     * Lista las notas de crédito emitidas para un comprobante.
     *
     * <p>Exige {@code FACTURAS:VER}. Un identificador inexistente se traduce en 404.</p>
     *
     * @param id identificador del comprobante
     * @return las notas de crédito de la más reciente a la más antigua (200)
     */
    @GetMapping("/{id}/notas-credito")
    @PreAuthorize("hasAuthority('FACTURAS:VER')")
    public ResponseEntity<List<Map<String, Object>>> obtenerNotasCredito(@PathVariable Long id) {
        return ResponseEntity.ok(facturaService.obtenerNotasCredito(id));
    }

    /**
     * Descarga el PDF del comprobante.
     *
     * <p>Exige {@code FACTURAS:VER} o {@code FACTURAS:EXPORTAR}. El documento
     * se genera en el backend con los datos persistidos del taller y del
     * comprobante.</p>
     *
     * @param id identificador de la factura o boleta
     * @return archivo PDF (200)
     */
    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyAuthority('FACTURAS:VER', 'FACTURAS:EXPORTAR')")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable Long id) {
        byte[] archivo = facturaPdfService.generar(id);
        String nombre = "comprobante-" + id + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.EXPIRES, "0")
                .body(archivo);
    }
}
