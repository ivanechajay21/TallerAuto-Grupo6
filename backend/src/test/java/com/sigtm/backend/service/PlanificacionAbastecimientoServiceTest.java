package com.sigtm.backend.service;

import com.sigtm.backend.dto.ActualizarPlanCompraRequest;
import com.sigtm.backend.dto.CrearPlanCompraRequest;
import com.sigtm.backend.dto.RegistrarPronosticoDemandaRequest;
import com.sigtm.backend.exception.BusinessConflictException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.*;
import com.sigtm.backend.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlanificacionAbastecimientoServiceTest {
    @Mock private PronosticoDemandaRepository pronosticos;
    @Mock private PlanCompraRepository planes;
    @Mock private ProductoRepository productos;
    @Mock private SolicitudCompraRepository solicitudes;
    @Mock private AuditoriaService auditoria;

    private PlanificacionAbastecimientoService service() {
        return new PlanificacionAbastecimientoService(pronosticos, planes, productos, solicitudes, auditoria);
    }

    @Test
    void registraPronosticoNuevoParaProductoExistente() {
        Producto producto = producto(3L, "ACE-3", 4);
        when(productos.findById(3L)).thenReturn(Optional.of(producto));
        when(pronosticos.findByProductIdAndPeriod(3L, "2026-11")).thenReturn(Optional.empty());
        when(pronosticos.save(any())).thenAnswer(invocation -> {
            PronosticoDemanda value = invocation.getArgument(0);
            value.setId(10L);
            return value;
        });

        PronosticoDemanda saved = service().registrarPronostico(3L,
                new RegistrarPronosticoDemandaRequest("2026-11", 12, 3, "Campaña de invierno"));

        assertEquals(10L, saved.getId());
        assertEquals(producto, saved.getProduct());
        assertEquals(12, saved.getForecastQuantity());
        assertEquals(3, saved.getSafetyStock());
        assertNotNull(saved.getRegisteredAt());
        verify(auditoria).registrar(eq("UPSERT"), eq("PRONOSTICO_DEMANDA"), eq(10L), contains("ACE-3"));
    }

    @Test
    void actualizaPronosticoDelMismoProductoYPeriodo() {
        Producto producto = producto(3L, "ACE-3", 4);
        PronosticoDemanda existing = PronosticoDemanda.builder().id(8L).product(producto).period("2026-11")
                .forecastQuantity(4).safetyStock(1).build();
        when(productos.findById(3L)).thenReturn(Optional.of(producto));
        when(pronosticos.findByProductIdAndPeriod(3L, "2026-11")).thenReturn(Optional.of(existing));
        when(pronosticos.save(existing)).thenReturn(existing);

        PronosticoDemanda saved = service().registrarPronostico(3L,
                new RegistrarPronosticoDemandaRequest("2026-11", 20, 5, "Ajustado"));

        assertSame(existing, saved);
        assertEquals(20, existing.getForecastQuantity());
        assertEquals(5, existing.getSafetyStock());
        assertEquals("Ajustado", existing.getNotes());
        verify(pronosticos).save(existing);
    }

    @Test
    void generaPlanSoloParaProductosCuyaDemandaSuperaElStock() {
        Producto requiere = producto(1L, "FILTRO", 3);
        Producto cubierto = producto(2L, "BUJIA", 20);
        PronosticoDemanda uno = PronosticoDemanda.builder().product(requiere).period("2026-11")
                .forecastQuantity(10).safetyStock(2).build();
        PronosticoDemanda dos = PronosticoDemanda.builder().product(cubierto).period("2026-11")
                .forecastQuantity(8).safetyStock(2).build();
        when(pronosticos.findByPeriodOrderByProductNameAsc("2026-11")).thenReturn(List.of(uno, dos));
        when(planes.save(any())).thenAnswer(invocation -> {
            PlanCompra plan = invocation.getArgument(0);
            plan.setId(30L);
            return plan;
        });

        PlanCompra plan = service().generarDesdePronosticos("2026-11", "Revisar proveedor");

        assertEquals("BORRADOR", plan.getStatus());
        assertEquals(1, plan.getItems().size());
        DetallePlanCompra line = plan.getItems().getFirst();
        assertEquals(requiere, line.getProduct());
        assertEquals(9, line.getSuggestedQuantity());
        assertEquals(3, line.getStockAtPlanning());
        assertEquals(10, line.getForecastQuantity());
        verify(auditoria).registrar(eq("CREATE"), eq("PLAN_COMPRA"), eq(30L), contains("pronósticos"));
    }

    @Test
    void noCreaPlanCuandoElInventarioCubreTodoElPronostico() {
        Producto producto = producto(1L, "FILTRO", 20);
        PronosticoDemanda entry = PronosticoDemanda.builder().product(producto).period("2026-11")
                .forecastQuantity(10).safetyStock(2).build();
        when(pronosticos.findByPeriodOrderByProductNameAsc("2026-11")).thenReturn(List.of(entry));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().generarDesdePronosticos("2026-11", null));

        assertTrue(error.getMessage().contains("inventario"));
        verify(planes, never()).save(any());
    }

    @Test
    void creaPlanManualConInventarioConservadoEnCadaLinea() {
        Producto producto = producto(4L, "CORREA", 7);
        when(productos.findById(4L)).thenReturn(Optional.of(producto));
        when(planes.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PlanCompra plan = service().crearPlan(new CrearPlanCompraRequest("2026-12", "Compra estacional",
                List.of(new CrearPlanCompraRequest.Item(4L, 15))));

        assertEquals("2026-12", plan.getPeriod());
        assertEquals("Compra estacional", plan.getNotes());
        assertEquals(15, plan.getItems().getFirst().getSuggestedQuantity());
        assertEquals(7, plan.getItems().getFirst().getStockAtPlanning());
        assertEquals(0, plan.getItems().getFirst().getForecastQuantity());
    }

    @Test
    void rechazaProductoRepetidoEnPlanManual() {
        Producto producto = producto(4L, "CORREA", 7);
        when(productos.findById(4L)).thenReturn(Optional.of(producto));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service().crearPlan(
                new CrearPlanCompraRequest("2026-12", null, List.of(
                        new CrearPlanCompraRequest.Item(4L, 2), new CrearPlanCompraRequest.Item(4L, 3)))));

        assertTrue(error.getMessage().contains("repetirse"));
        verify(planes, never()).save(any());
    }

    @Test
    void conviertePlanBorradorEnSolicitudPendienteSinCrearOrdenDirecta() {
        Producto producto = producto(8L, "BOMBA", 1);
        PlanCompra plan = PlanCompra.builder().id(18L).code("PC-202611-ABC").status("BORRADOR").build();
        plan.getItems().add(DetallePlanCompra.builder().plan(plan).product(producto).suggestedQuantity(9)
                .stockAtPlanning(1).forecastQuantity(6).build());
        when(planes.findById(18L)).thenReturn(Optional.of(plan));
        when(solicitudes.save(any())).thenAnswer(invocation -> {
            SolicitudCompra request = invocation.getArgument(0);
            request.setId(90L);
            return request;
        });
        when(planes.save(plan)).thenReturn(plan);

        SolicitudCompra request = service().convertirEnSolicitud(18L);

        assertEquals("PENDIENTE", request.getStatus());
        assertTrue(request.getCode().startsWith("SC-PL-"));
        assertEquals(1, request.getItems().size());
        assertEquals(producto, request.getItems().getFirst().getProduct());
        assertEquals(9, request.getItems().getFirst().getQuantity());
        assertEquals("CONVERTIDO", plan.getStatus());
        verify(auditoria).registrar(eq("CREATE"), eq("SOLICITUD_COMPRA"), eq(90L), contains("PC-202611-ABC"));
    }

    @Test
    void noConvierteDosVecesElMismoPlan() {
        PlanCompra plan = PlanCompra.builder().id(18L).status("CONVERTIDO").build();
        when(planes.findById(18L)).thenReturn(Optional.of(plan));

        assertThrows(IllegalArgumentException.class, () -> service().convertirEnSolicitud(18L));

        verify(solicitudes, never()).save(any());
    }

    @Test
    void actualizaPlanEnBorradorReemplazandoLineasYConservandoPronostico() {
        Producto filtro = producto(1L, "FILTRO", 3);
        Producto bujia = producto(2L, "BUJIA", 9);
        PlanCompra plan = PlanCompra.builder().id(40L).code("PC-202611-ABC").period("2026-11")
                .status("BORRADOR").notes("Anterior").build();
        plan.getItems().add(DetallePlanCompra.builder().plan(plan).product(filtro).suggestedQuantity(5)
                .stockAtPlanning(1).forecastQuantity(10).build());
        when(planes.findById(40L)).thenReturn(Optional.of(plan));
        when(productos.findById(1L)).thenReturn(Optional.of(filtro));
        when(productos.findById(2L)).thenReturn(Optional.of(bujia));
        when(planes.saveAndFlush(plan)).thenReturn(plan);

        PlanCompra saved = service().actualizarPlan(40L, new ActualizarPlanCompraRequest("2026-12", "Actualizado",
                List.of(new ActualizarPlanCompraRequest.Item(1L, 8),
                        new ActualizarPlanCompraRequest.Item(2L, 4))));

        assertEquals("2026-12", saved.getPeriod());
        assertEquals("Actualizado", saved.getNotes());
        assertEquals("BORRADOR", saved.getStatus());
        assertEquals(2, saved.getItems().size());
        DetallePlanCompra filtroActualizado = saved.getItems().stream()
                .filter(line -> line.getProduct().getId().equals(1L)).findFirst().orElseThrow();
        assertEquals(8, filtroActualizado.getSuggestedQuantity());
        assertEquals(3, filtroActualizado.getStockAtPlanning());
        assertEquals(10, filtroActualizado.getForecastQuantity());
        DetallePlanCompra bujiaNueva = saved.getItems().stream()
                .filter(line -> line.getProduct().getId().equals(2L)).findFirst().orElseThrow();
        assertEquals(4, bujiaNueva.getSuggestedQuantity());
        assertEquals(9, bujiaNueva.getStockAtPlanning());
        assertEquals(0, bujiaNueva.getForecastQuantity());
        verify(auditoria).registrar(eq("UPDATE"), eq("PLAN_COMPRA"), eq(40L), contains("2 línea"));
    }

    @Test
    void noActualizaPlanFueraDeBorrador() {
        PlanCompra plan = PlanCompra.builder().id(41L).code("PC-202611-XYZ").period("2026-11")
                .status("CONVERTIDO").build();
        when(planes.findById(41L)).thenReturn(Optional.of(plan));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service().actualizarPlan(
                41L, new ActualizarPlanCompraRequest("2026-12", null,
                        List.of(new ActualizarPlanCompraRequest.Item(1L, 2)))));

        assertTrue(error.getMessage().contains("BORRADOR"));
        verify(planes, never()).saveAndFlush(any());
    }

    @Test
    void rechazaProductoInactivoAlActualizarPlan() {
        Producto inactivo = producto(3L, "VIEJO", 2);
        inactivo.setActive(false);
        PlanCompra plan = PlanCompra.builder().id(42L).code("PC-202611-DEF").period("2026-11")
                .status("BORRADOR").build();
        when(planes.findById(42L)).thenReturn(Optional.of(plan));
        when(productos.findById(3L)).thenReturn(Optional.of(inactivo));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service().actualizarPlan(
                42L, new ActualizarPlanCompraRequest("2026-11", null,
                        List.of(new ActualizarPlanCompraRequest.Item(3L, 2)))));

        assertTrue(error.getMessage().contains("inactivo"));
        verify(planes, never()).saveAndFlush(any());
    }

    @Test
    void eliminaPlanBorradorSinSolicitudAsociada() {
        PlanCompra plan = PlanCompra.builder().id(43L).code("PC-202611-GHI").period("2026-11")
                .status("BORRADOR").build();
        when(planes.findById(43L)).thenReturn(Optional.of(plan));
        when(solicitudes.findAllByOrderByRequestedAtDesc()).thenReturn(List.of());

        service().eliminarPlan(43L);

        verify(planes).delete(plan);
        verify(auditoria).registrar(eq("DELETE"), eq("PLAN_COMPRA"), eq(43L), contains("PC-202611-GHI"));
    }

    @Test
    void noEliminaPlanConvertidoNiConSolicitudAsociada() {
        PlanCompra convertido = PlanCompra.builder().id(44L).code("PC-202611-JKL").period("2026-11")
                .status("CONVERTIDO").build();
        when(planes.findById(44L)).thenReturn(Optional.of(convertido));
        assertThrows(BusinessConflictException.class, () -> service().eliminarPlan(44L));

        PlanCompra conSolicitud = PlanCompra.builder().id(45L).code("PC-202611-MNO").period("2026-11")
                .status("BORRADOR").build();
        SolicitudCompra solicitud = SolicitudCompra.builder().id(90L).code("SC-PL-ABC")
                .requestedAt(LocalDateTime.now()).status("PENDIENTE")
                .notes("Generada desde PC-202611-MNO: revisión mensual").build();
        when(planes.findById(45L)).thenReturn(Optional.of(conSolicitud));
        when(solicitudes.findAllByOrderByRequestedAtDesc()).thenReturn(List.of(solicitud));
        BusinessConflictException error = assertThrows(BusinessConflictException.class,
                () -> service().eliminarPlan(45L));

        assertTrue(error.getMessage().contains("solicitud"));
        verify(planes, never()).delete(any());
    }

    @Test
    void fallaConProductoOPlanInexistente() {
        when(productos.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service().registrarPronostico(99L,
                new RegistrarPronosticoDemandaRequest("2026-11", 1, 0, null)));
        when(planes.findById(77L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service().convertirEnSolicitud(77L));
    }

    @Test
    void eliminaPronosticoExistenteYAudita() {
        Producto producto = producto(3L, "ACE-3", 4);
        PronosticoDemanda forecast = PronosticoDemanda.builder().id(9L).product(producto).period("2026-11")
                .forecastQuantity(12).safetyStock(3).build();
        when(pronosticos.findById(9L)).thenReturn(Optional.of(forecast));

        service().eliminarPronostico(9L);

        verify(pronosticos).delete(forecast);
        verify(auditoria).registrar(eq("DELETE"), eq("PRONOSTICO_DEMANDA"), eq(9L), contains("2026-11"));
    }

    @Test
    void noEliminaPronosticoInexistente() {
        when(pronosticos.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().eliminarPronostico(99L));

        verify(pronosticos, never()).delete(any());
    }

    private Producto producto(Long id, String code, int stock) {
        return Producto.builder().id(id).code(code).name(code).purchasePrice(BigDecimal.TEN).salePrice(BigDecimal.TEN)
                .currentStock(stock).minStock(4).active(true).build();
    }
}
