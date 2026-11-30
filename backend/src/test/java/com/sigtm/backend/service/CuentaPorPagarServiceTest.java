package com.sigtm.backend.service;

import com.sigtm.backend.dto.ActualizarFacturaProveedorRequest;
import com.sigtm.backend.dto.CrearFacturaProveedorRequest;
import com.sigtm.backend.dto.RegistrarPagoProveedorRequest;
import com.sigtm.backend.model.FacturaProveedor;
import com.sigtm.backend.model.OrdenCompra;
import com.sigtm.backend.model.PagoProveedor;
import com.sigtm.backend.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CuentaPorPagarServiceTest {
    @Mock private FacturaProveedorRepository invoices;
    @Mock private PagoProveedorRepository payments;
    @Mock private OrdenCompraRepository orders;
    @Mock private AuditoriaService audit;

    private CuentaPorPagarService service() { return new CuentaPorPagarService(invoices, payments, orders, audit); }

    @Test
    void registraPagoParcialYConservaSaldo() {
        FacturaProveedor invoice = invoice("100");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(invoices.save(invoice)).thenReturn(invoice);

        FacturaProveedor result = service().pagar(1L, new RegistrarPagoProveedorRequest(new BigDecimal("40"), "CARD", "OP-1"));

        assertEquals(new BigDecimal("60"), result.getBalance());
        assertEquals("PARCIAL", result.getStatus());
        verify(payments).save(any());
        verify(audit).registrar(eq("UPDATE"), eq("FACTURA_PROVEEDOR"), eq(1L), contains("40"));
    }

    @Test
    void marcaFacturaPagadaAlCubrirSaldo() {
        FacturaProveedor invoice = invoice("75");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(invoices.save(invoice)).thenReturn(invoice);

        FacturaProveedor result = service().pagar(1L, new RegistrarPagoProveedorRequest(new BigDecimal("75"), "CASH", null));

        assertEquals(BigDecimal.ZERO, result.getBalance());
        assertEquals("PAGADA", result.getStatus());
    }

    @Test
    void impidePagoMayorQueSaldo() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));

        assertThrows(IllegalArgumentException.class, () -> service().pagar(1L,
                new RegistrarPagoProveedorRequest(new BigDecimal("51"), "CASH", null)));
        verify(payments, never()).save(any());
    }

    @Test
    void rechazaMetodoDePagoNoPermitido() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));

        assertThrows(IllegalArgumentException.class, () -> service().pagar(1L,
                new RegistrarPagoProveedorRequest(new BigDecimal("10"), "BITCOIN", null)));
        verify(payments, never()).save(any());
    }

    @Test
    void anulaFacturaSinPagos() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(payments.existsBySupplierInvoiceId(1L)).thenReturn(false);
        when(invoices.save(invoice)).thenReturn(invoice);

        FacturaProveedor result = service().anular(1L);

        assertEquals("ANULADA", result.getStatus());
        verify(audit).registrar(eq("UPDATE"), eq("FACTURA_PROVEEDOR"), eq(1L), contains("anulada"));
    }

    @Test
    void rechazaAnulacionConPagosRegistrados() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(payments.existsBySupplierInvoiceId(1L)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service().anular(1L));
        verify(invoices, never()).save(any());
    }

    @Test
    void permiteFacturacionParcialHastaElTotalDeLaOrden() {
        OrdenCompra order = OrdenCompra.builder().id(9L).status("RECIBIDA")
                .total(new BigDecimal("100")).build();
        when(invoices.findByNumber("FP-PARCIAL")).thenReturn(Optional.empty());
        when(orders.findDetailedById(9L)).thenReturn(Optional.of(order));
        when(invoices.sumActiveTotalByPurchaseOrderId(9L)).thenReturn(new BigDecimal("40"));
        when(invoices.save(any(FacturaProveedor.class))).thenAnswer(i -> {
            FacturaProveedor value = i.getArgument(0);
            value.setId(2L);
            return value;
        });

        FacturaProveedor result = service().crear(new CrearFacturaProveedorRequest(9L, "FP-PARCIAL",
                LocalDate.now(), LocalDate.now().plusDays(30), new BigDecimal("60")));

        assertEquals(new BigDecimal("60"), result.getBalance());
        assertEquals("PENDIENTE", result.getStatus());
    }

    @Test
    void actualizaFacturaPendienteSinPagosYRecalculaSaldo() {
        FacturaProveedor invoice = invoice("100");
        invoice.setIssueDate(LocalDate.of(2026, 1, 5));
        invoice.setDueDate(LocalDate.of(2026, 2, 5));
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(invoices.save(invoice)).thenReturn(invoice);

        FacturaProveedor result = service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-9",
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1), new BigDecimal("180")));

        assertEquals("FP-9", result.getNumber());
        assertEquals(new BigDecimal("180"), result.getTotal());
        assertEquals(new BigDecimal("180"), result.getBalance());
        assertEquals("PENDIENTE", result.getStatus());
        verify(audit).registrar(eq("UPDATE"), eq("FACTURA_PROVEEDOR"), eq(1L), contains("actualizada"));
    }

    @Test
    void editaFacturaParcialConPagosYRecalculaSaldoYEstado() {
        FacturaProveedor invoice = invoice("40");
        invoice.setTotal(new BigDecimal("100"));
        invoice.setStatus("PARCIAL");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(payments.findBySupplierInvoiceIdOrderByPaidAtDesc(1L))
                .thenReturn(List.of(pago("25"), pago("35")));
        when(invoices.save(invoice)).thenReturn(invoice);

        FacturaProveedor result = service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1), new BigDecimal("150")));

        assertEquals("FP-2", result.getNumber());
        assertEquals(new BigDecimal("150"), result.getTotal());
        assertEquals(new BigDecimal("90"), result.getBalance());
        assertEquals("PARCIAL", result.getStatus());
        verify(audit).registrar(eq("UPDATE"), eq("FACTURA_PROVEEDOR"), eq(1L), contains("actualizada"));
    }

    @Test
    void rechazaEdicionCuandoElTotalEsMenorALosPagos() {
        FacturaProveedor invoice = invoice("40");
        invoice.setStatus("PARCIAL");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(payments.findBySupplierInvoiceIdOrderByPaidAtDesc(1L))
                .thenReturn(List.of(pago("60")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                        LocalDate.now(), LocalDate.now().plusDays(10), new BigDecimal("50"))));

        assertTrue(error.getMessage().contains("menor a los pagos"));
        verify(invoices, never()).save(any());
    }

    @Test
    void marcaPagadaCuandoElNuevoTotalIgualaLosPagos() {
        FacturaProveedor invoice = invoice("40");
        invoice.setStatus("PARCIAL");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(payments.findBySupplierInvoiceIdOrderByPaidAtDesc(1L))
                .thenReturn(List.of(pago("60")));
        when(invoices.save(invoice)).thenReturn(invoice);

        FacturaProveedor result = service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                LocalDate.now(), LocalDate.now().plusDays(10), new BigDecimal("60")));

        assertEquals(BigDecimal.ZERO, result.getBalance());
        assertEquals("PAGADA", result.getStatus());
        verify(audit).registrar(eq("UPDATE"), eq("FACTURA_PROVEEDOR"), eq(1L), contains("actualizada"));
    }

    @Test
    void rechazaEdicionDeFacturaPagada() {
        FacturaProveedor invoice = invoice("0");
        invoice.setStatus("PAGADA");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                        LocalDate.now(), LocalDate.now().plusDays(10), new BigDecimal("50"))));

        assertTrue(error.getMessage().contains("PAGADA"));
        verify(invoices, never()).save(any());
    }

    @Test
    void rechazaEdicionDeFacturaAnulada() {
        FacturaProveedor invoice = invoice("50");
        invoice.setStatus("ANULADA");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                        LocalDate.now(), LocalDate.now().plusDays(10), new BigDecimal("50"))));

        assertTrue(error.getMessage().contains("ANULADA"));
        verify(invoices, never()).save(any());
    }

    @Test
    void rechazaEdicionConNumeroDuplicado() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        when(invoices.findByNumber("FP-9"))
                .thenReturn(Optional.of(FacturaProveedor.builder().id(2L).number("FP-9").build()));

        assertThrows(com.sigtm.backend.exception.DuplicateResourceException.class,
                () -> service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-9",
                        LocalDate.now(), LocalDate.now().plusDays(10), new BigDecimal("50"))));

        verify(invoices, never()).save(any());
    }

    @Test
    void rechazaEdicionConTotalInvalido() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                        LocalDate.now(), LocalDate.now().plusDays(10), BigDecimal.ZERO)));

        assertTrue(error.getMessage().contains("mayor a cero"));
        verify(invoices, never()).save(any());
    }

    @Test
    void rechazaEdicionConFechasInvalidas() {
        FacturaProveedor invoice = invoice("50");
        when(invoices.findByIdForUpdate(1L)).thenReturn(Optional.of(invoice));
        LocalDate emision = LocalDate.of(2026, 5, 10);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizar(1L, new ActualizarFacturaProveedorRequest("FP-2",
                        emision, emision.minusDays(1), new BigDecimal("50"))));

        assertTrue(error.getMessage().contains("vencimiento"));
        verify(invoices, never()).save(any());
    }

    @Test
    void fallaAlEditarFacturaInexistente() {
        when(invoices.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(com.sigtm.backend.exception.ResourceNotFoundException.class,
                () -> service().actualizar(99L, new ActualizarFacturaProveedorRequest("FP-2",
                        LocalDate.now(), LocalDate.now().plusDays(10), new BigDecimal("50"))));
    }

    @Test
    void rechazaFacturacionAcumuladaQueSuperaLaOrden() {
        OrdenCompra order = OrdenCompra.builder().id(9L).status("RECIBIDA")
                .total(new BigDecimal("100")).build();
        when(invoices.findByNumber("FP-EXCEDIDA")).thenReturn(Optional.empty());
        when(orders.findDetailedById(9L)).thenReturn(Optional.of(order));
        when(invoices.sumActiveTotalByPurchaseOrderId(9L)).thenReturn(new BigDecimal("90"));

        assertThrows(IllegalArgumentException.class, () -> service().crear(new CrearFacturaProveedorRequest(
                9L, "FP-EXCEDIDA", LocalDate.now(), LocalDate.now().plusDays(30), new BigDecimal("20"))));
        verify(invoices, never()).save(any());
    }

    private FacturaProveedor invoice(String balance) {
        return FacturaProveedor.builder().id(1L).number("FP-1").purchaseOrder(OrdenCompra.builder().build())
                .total(new BigDecimal(balance)).balance(new BigDecimal(balance)).status("PENDIENTE").build();
    }

    private PagoProveedor pago(String amount) {
        return PagoProveedor.builder().amount(new BigDecimal(amount)).build();
    }
}
