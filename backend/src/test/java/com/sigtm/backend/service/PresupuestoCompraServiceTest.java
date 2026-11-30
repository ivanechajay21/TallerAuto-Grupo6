package com.sigtm.backend.service;

import com.sigtm.backend.model.OrdenCompra;
import com.sigtm.backend.model.PresupuestoCompra;
import com.sigtm.backend.repository.OrdenCompraRepository;
import com.sigtm.backend.repository.PresupuestoCompraRepository;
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
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresupuestoCompraServiceTest {
    @Mock private PresupuestoCompraRepository budgets;
    @Mock private OrdenCompraRepository orders;
    @Mock private AuditoriaService audit;

    @Test
    void marcaAlertaCuandoElConsumoAlcanzaElUmbral() {
        PresupuestoCompra budget = PresupuestoCompra.builder().period("2026-10").limitAmount(new BigDecimal("1000"))
                .alertPercentage(80).active(true).build();
        OrdenCompra order = OrdenCompra.builder().status("PENDIENTE").issueDate(LocalDate.of(2026, 10, 10))
                .total(new BigDecimal("850")).build();
        when(budgets.findByPeriod("2026-10")).thenReturn(Optional.of(budget));
        when(orders.findAll()).thenReturn(List.of(order));

        var state = new PresupuestoCompraService(budgets, orders, audit).estado("2026-10");

        assertEquals("ALERTA", state.status());
        assertEquals(new BigDecimal("150"), state.availableAmount());
        assertEquals(new BigDecimal("85.00"), state.percentageUsed());
        assertEquals(80, state.alertPercentage());
    }

    @Test
    void marcaExcedidoCuandoLasOrdenesSuperanElLimite() {
        PresupuestoCompra budget = PresupuestoCompra.builder().period("2026-10").limitAmount(new BigDecimal("1000"))
                .alertPercentage(80).active(true).build();
        OrdenCompra order = OrdenCompra.builder().status("PENDIENTE").issueDate(LocalDate.of(2026, 10, 10))
                .total(new BigDecimal("1200")).build();
        when(budgets.findByPeriod("2026-10")).thenReturn(Optional.of(budget));
        when(orders.findAll()).thenReturn(List.of(order));

        var state = new PresupuestoCompraService(budgets, orders, audit).estado("2026-10");

        assertEquals("EXCEDIDO", state.status());
        assertEquals(new BigDecimal("-200"), state.availableAmount());
    }

    @Test
    void ignoraOrdenesAnuladasYDeOtrosPeriodos() {
        PresupuestoCompra budget = PresupuestoCompra.builder().period("2026-10").limitAmount(new BigDecimal("1000"))
                .alertPercentage(80).active(true).build();
        OrdenCompra cancelled = OrdenCompra.builder().status("ANULADA").issueDate(LocalDate.of(2026, 10, 10)).total(new BigDecimal("900")).build();
        OrdenCompra anotherMonth = OrdenCompra.builder().status("PENDIENTE").issueDate(LocalDate.of(2026, 9, 10)).total(new BigDecimal("900")).build();
        when(budgets.findByPeriod("2026-10")).thenReturn(Optional.of(budget));
        when(orders.findAll()).thenReturn(List.of(cancelled, anotherMonth));

        var state = new PresupuestoCompraService(budgets, orders, audit).estado("2026-10");

        assertEquals(BigDecimal.ZERO, state.committedAmount());
        assertEquals("DISPONIBLE", state.status());
    }

    @Test
    void actualizaElPresupuestoDelMismoPeriodoEnLugarDeDuplicarlo() {
        PresupuestoCompra existing = PresupuestoCompra.builder()
                .id(9L).period("2026-11").limitAmount(new BigDecimal("500"))
                .alertPercentage(70).active(true).build();
        when(budgets.findByPeriod("2026-11")).thenReturn(Optional.of(existing));
        when(budgets.save(any(PresupuestoCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PresupuestoCompra saved = new PresupuestoCompraService(budgets, orders, audit)
                .guardar(PresupuestoCompra.builder().period("2026-11")
                        .limitAmount(new BigDecimal("800")).alertPercentage(90).build());

        assertEquals(9L, saved.getId());
        assertEquals(new BigDecimal("800"), saved.getLimitAmount());
        assertEquals(90, saved.getAlertPercentage());
        verify(budgets).save(existing);
    }

    @Test
    void desactivaPresupuestoYElEstadoSigueSiendoCoherente() {
        PresupuestoCompra budget = PresupuestoCompra.builder()
                .id(9L).period("2026-11").limitAmount(new BigDecimal("500"))
                .alertPercentage(70).active(true).build();
        when(budgets.findByPeriod("2026-11")).thenReturn(Optional.of(budget));
        when(budgets.save(budget)).thenReturn(budget);
        when(orders.findAll()).thenReturn(List.of());

        PresupuestoCompraService service = new PresupuestoCompraService(budgets, orders, audit);
        service.desactivar("2026-11");

        assertFalse(budget.getActive());
        verify(budgets).save(budget);
        verify(audit).registrar(eq("DELETE"), eq("PRESUPUESTO_COMPRA"), eq(9L), contains("desactivado"));

        var state = service.estado("2026-11");

        assertEquals("INACTIVO", state.status());
        assertFalse(state.active());
        assertEquals(BigDecimal.ZERO, state.percentageUsed());
        assertEquals(BigDecimal.ZERO, state.availableAmount());
        assertEquals(new BigDecimal("500"), state.limitAmount());
    }

    @Test
    void guardarReactivaUnPresupuestoDesactivado() {
        PresupuestoCompra existing = PresupuestoCompra.builder()
                .id(9L).period("2026-11").limitAmount(new BigDecimal("500"))
                .alertPercentage(70).active(false).build();
        when(budgets.findByPeriod("2026-11")).thenReturn(Optional.of(existing));
        when(budgets.save(any(PresupuestoCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PresupuestoCompra saved = new PresupuestoCompraService(budgets, orders, audit)
                .guardar(PresupuestoCompra.builder().period("2026-11")
                        .limitAmount(new BigDecimal("900")).alertPercentage(85).active(true).build());

        assertTrue(saved.getActive());
        assertEquals(new BigDecimal("900"), saved.getLimitAmount());
        assertEquals(85, saved.getAlertPercentage());
    }

    @Test
    void desactivarPresupuestoInexistenteLanzaNotFound() {
        when(budgets.findByPeriod("2026-11")).thenReturn(Optional.empty());

        assertThrows(com.sigtm.backend.exception.ResourceNotFoundException.class,
                () -> new PresupuestoCompraService(budgets, orders, audit).desactivar("2026-11"));

        verify(budgets, never()).save(any());
    }

    @Test
    void rechazaPeriodoConFormatoInvalido() {
        assertThrows(IllegalArgumentException.class, () -> new PresupuestoCompraService(budgets, orders, audit)
                .guardar(PresupuestoCompra.builder().period("2026/11")
                        .limitAmount(new BigDecimal("800")).alertPercentage(90).build()));
    }
}
