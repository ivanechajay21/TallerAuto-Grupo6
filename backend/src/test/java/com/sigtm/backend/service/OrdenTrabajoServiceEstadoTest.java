package com.sigtm.backend.service;

import com.sigtm.backend.model.ItemOrdenTrabajo;
import com.sigtm.backend.model.OrdenTrabajo;
import com.sigtm.backend.model.RecepcionVehiculo;
import com.sigtm.backend.repository.CitaRepository;
import com.sigtm.backend.repository.ClienteRepository;
import com.sigtm.backend.repository.FacturaRepository;
import com.sigtm.backend.repository.ItemOrdenTrabajoRepository;
import com.sigtm.backend.repository.MovimientoInventarioRepository;
import com.sigtm.backend.repository.OrdenTrabajoRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.RecepcionVehiculoRepository;
import com.sigtm.backend.repository.ServicioCatalogoRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.repository.VehiculoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de la máquina de estados de órdenes, ítems y de la sincronización
 * Recepción ↔ Orden.
 */
@ExtendWith(MockitoExtension.class)
class OrdenTrabajoServiceEstadoTest {

    @Mock
    private OrdenTrabajoRepository ordenTrabajoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private VehiculoRepository vehiculoRepository;

    @Mock
    private CitaRepository citaRepository;

    @Mock
    private ItemOrdenTrabajoRepository itemOrdenTrabajoRepository;

    @Mock
    private ServicioCatalogoRepository servicioCatalogoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private CodeGeneratorService codeGeneratorService;

    @Mock
    private NotificacionService notificacionService;

    @Mock
    private AuditoriaService auditoriaService;

    @Mock
    private ProductoService productoService;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private MovimientoInventarioRepository movimientoInventarioRepository;

    @Mock
    private FacturaRepository facturaRepository;

    @Mock
    private RecepcionVehiculoRepository recepcionVehiculoRepository;

    @InjectMocks
    private OrdenTrabajoService service;

    private OrdenTrabajo orden(Long id, String estado) {
        return OrdenTrabajo.builder()
                .id(id)
                .orderNumber("OT-00000" + id)
                .status(estado)
                .priority("NORMAL")
                .receptionDate(LocalDateTime.now())
                .items(new ArrayList<>())
                .build();
    }

    private ItemOrdenTrabajo item(Long id, String estado) {
        return ItemOrdenTrabajo.builder()
                .id(id)
                .description("Cambio de aceite")
                .price(new BigDecimal("100.00"))
                .quantity(1)
                .status(estado)
                .workOrder(OrdenTrabajo.builder().id(1L).orderNumber("OT-000001").build())
                .build();
    }

    static Stream<Arguments> transicionesValidasOrden() {
        return Stream.of(
                Arguments.of("RECIBIDO", "EN_DIAGNOSTICO"),
                Arguments.of("EN_DIAGNOSTICO", "DIAGNOSTICO_REALIZADO"),
                Arguments.of("DIAGNOSTICO_REALIZADO", "PENDIENTE_APROBACION"),
                Arguments.of("PENDIENTE_APROBACION", "EN_REPARACION"),
                Arguments.of("EN_REPARACION", "LISTO_PARA_ENTREGA"),
                Arguments.of("LISTO_PARA_ENTREGA", "FINALIZADO"),
                Arguments.of("EN_REPARACION", "PAUSADO"),
                Arguments.of("PAUSADO", "EN_REPARACION"));
    }

    @ParameterizedTest(name = "orden {0} → {1} permitida")
    @MethodSource("transicionesValidasOrden")
    @DisplayName("actualizarEstado acepta las transiciones canónicas y audita STATUS")
    void actualizarEstado_transicionValida(String desde, String hacia) {
        OrdenTrabajo orden = orden(1L, desde);
        when(ordenTrabajoRepository.findById(1L)).thenReturn(Optional.of(orden));
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.actualizarEstado(1L, " " + hacia.toLowerCase() + " ");

        assertEquals(hacia, resultado.get("status"));
        assertEquals(hacia, orden.getStatus());
        verify(auditoriaService).registrar(eq("STATUS"), eq("ORDEN_TRABAJO"), eq(1L),
                contains("pasó de " + desde + " a " + hacia));
    }

    static Stream<Arguments> transicionesInvalidasOrden() {
        return Stream.of(
                Arguments.of("RECIBIDO", "EN_REPARACION"),
                Arguments.of("RECIBIDO", "FINALIZADO"),
                Arguments.of("EN_DIAGNOSTICO", "FINALIZADO"),
                Arguments.of("LISTO_PARA_ENTREGA", "EN_REPARACION"),
                Arguments.of("PAUSADO", "LISTO_PARA_ENTREGA"),
                Arguments.of("FINALIZADO", "EN_REPARACION"),
                Arguments.of("ENTREGADO", "EN_REPARACION"),
                Arguments.of("ANULADA", "RECIBIDO"));
    }

    @ParameterizedTest(name = "orden {0} → {1} rechazada")
    @MethodSource("transicionesInvalidasOrden")
    @DisplayName("actualizarEstado rechaza transiciones fuera de la máquina (400)")
    void actualizarEstado_transicionInvalida(String desde, String hacia) {
        when(ordenTrabajoRepository.findById(1L)).thenReturn(Optional.of(orden(1L, desde)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarEstado(1L, hacia));

        assertTrue(error.getMessage().contains("No se puede pasar"));
        verify(ordenTrabajoRepository, never()).save(any(OrdenTrabajo.class));
        verifyNoInteractions(notificacionService, auditoriaService, recepcionVehiculoRepository);
    }

    @Test
    @DisplayName("actualizarEstado rechaza estados desconocidos")
    void actualizarEstado_estadoDesconocido() {
        when(ordenTrabajoRepository.findById(1L)).thenReturn(Optional.of(orden(1L, "RECIBIDO")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarEstado(1L, "BORRADOR"));

        assertTrue(error.getMessage().contains("no reconocido"));
        verify(ordenTrabajoRepository, never()).save(any(OrdenTrabajo.class));
    }

    @Test
    @DisplayName("actualizarEstado rechaza un estado vacío")
    void actualizarEstado_estadoVacio() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarEstado(1L, "  "));

        assertTrue(error.getMessage().contains("obligatorio"));
        verifyNoInteractions(ordenTrabajoRepository);
    }

    @Test
    @DisplayName("repetir el estado actual es idempotente y no audita")
    void actualizarEstado_mismoEstado_esIdempotente() {
        when(ordenTrabajoRepository.findById(1L)).thenReturn(Optional.of(orden(1L, "EN_REPARACION")));

        Map<String, Object> resultado = service.actualizarEstado(1L, "en_reparacion");

        assertEquals("EN_REPARACION", resultado.get("status"));
        verify(ordenTrabajoRepository, never()).save(any(OrdenTrabajo.class));
        verifyNoInteractions(auditoriaService, notificacionService, recepcionVehiculoRepository);
    }

    @Test
    @DisplayName("actualizarEstado con ANULADA delega en la anulación existente")
    void actualizarEstado_anulada_delegaEnAnulacion() {
        OrdenTrabajo orden = orden(2L, "EN_REPARACION");
        when(ordenTrabajoRepository.findById(2L)).thenReturn(Optional.of(orden));
        when(facturaRepository.findByWorkOrderId(2L)).thenReturn(Optional.empty());
        when(recepcionVehiculoRepository.findByWorkOrderId(2L)).thenReturn(Optional.empty());
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.actualizarEstado(2L, "anulada");

        assertEquals("ANULADA", resultado.get("status"));
        assertEquals("ANULADA", orden.getStatus());
        verify(auditoriaService).registrar(eq("UPDATE"), eq("ORDEN_TRABAJO"), eq(2L),
                contains("Anulación de la orden OT-000002"));
    }

    @Test
    @DisplayName("al finalizar la orden la recepción enlazada pasa a ENTREGADO y se audita una vez")
    void actualizarEstado_finalizado_sincronizaRecepcion() {
        OrdenTrabajo orden = orden(3L, "LISTO_PARA_ENTREGA");
        RecepcionVehiculo recepcion = RecepcionVehiculo.builder()
                .id(50L)
                .code("REC-000050")
                .status("CON_ORDEN")
                .workOrder(orden)
                .build();

        when(ordenTrabajoRepository.findById(3L)).thenReturn(Optional.of(orden));
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(recepcionVehiculoRepository.findByWorkOrderId(3L)).thenReturn(Optional.of(recepcion));
        when(recepcionVehiculoRepository.save(any(RecepcionVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.actualizarEstado(3L, "FINALIZADO");

        assertEquals("FINALIZADO", resultado.get("status"));
        assertEquals("ENTREGADO", recepcion.getStatus());
        verify(recepcionVehiculoRepository).save(recepcion);
        verify(auditoriaService).registrar(eq("STATUS"), eq("RECEPCION"), eq(50L),
                contains("Entrega sincronizada"));
    }

    @Test
    @DisplayName("la sincronización no vuelve a auditar una recepción ya entregada")
    void actualizarEstado_finalizado_recepcionYaEntregada_noAudita() {
        OrdenTrabajo orden = orden(4L, "LISTO_PARA_ENTREGA");
        RecepcionVehiculo recepcion = RecepcionVehiculo.builder()
                .id(51L)
                .code("REC-000051")
                .status("ENTREGADO")
                .workOrder(orden)
                .build();

        when(ordenTrabajoRepository.findById(4L)).thenReturn(Optional.of(orden));
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(recepcionVehiculoRepository.findByWorkOrderId(4L)).thenReturn(Optional.of(recepcion));

        service.actualizarEstado(4L, "FINALIZADO");

        verify(recepcionVehiculoRepository, never()).save(any(RecepcionVehiculo.class));
        verify(auditoriaService, never()).registrar(eq("STATUS"), eq("RECEPCION"), any(), any());
    }

    @Test
    @DisplayName("finalizar una orden sin recepción enlazada no falla")
    void actualizarEstado_finalizado_sinRecepcion_noFalla() {
        OrdenTrabajo orden = orden(5L, "LISTO_PARA_ENTREGA");
        when(ordenTrabajoRepository.findById(5L)).thenReturn(Optional.of(orden));
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(recepcionVehiculoRepository.findByWorkOrderId(5L)).thenReturn(Optional.empty());

        Map<String, Object> resultado = service.actualizarEstado(5L, "FINALIZADO");

        assertEquals("FINALIZADO", resultado.get("status"));
        verify(recepcionVehiculoRepository, never()).save(any(RecepcionVehiculo.class));
    }

    @Test
    @DisplayName("ítem PENDING → IN_PROGRESS fija la fecha de inicio")
    void actualizarEstadoItem_pendingAInProgress() {
        ItemOrdenTrabajo item = item(10L, "PENDING");
        when(itemOrdenTrabajoRepository.findById(10L)).thenReturn(Optional.of(item));
        when(itemOrdenTrabajoRepository.save(any(ItemOrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.actualizarEstadoItem(10L, "in_progress");

        assertEquals("IN_PROGRESS", resultado.get("status"));
        assertNotNull(item.getStartDate());
        verify(auditoriaService).registrar(eq("STATUS"), eq("ITEM_ORDEN"), eq(10L),
                contains("cambió de PENDING a IN_PROGRESS"));
    }

    @Test
    @DisplayName("ítem IN_PROGRESS → COMPLETED fija la fecha de fin")
    void actualizarEstadoItem_inProgressACompleted() {
        ItemOrdenTrabajo item = item(11L, "IN_PROGRESS");
        when(itemOrdenTrabajoRepository.findById(11L)).thenReturn(Optional.of(item));
        when(itemOrdenTrabajoRepository.save(any(ItemOrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.actualizarEstadoItem(11L, "COMPLETED");

        assertEquals("COMPLETED", resultado.get("status"));
        assertNotNull(item.getEndDate());
    }

    @Test
    @DisplayName("ítem IN_PROGRESS → PENDING permite pausar/revertir el trabajo")
    void actualizarEstadoItem_inProgressAPending() {
        ItemOrdenTrabajo item = item(12L, "IN_PROGRESS");
        when(itemOrdenTrabajoRepository.findById(12L)).thenReturn(Optional.of(item));
        when(itemOrdenTrabajoRepository.save(any(ItemOrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.actualizarEstadoItem(12L, "PENDING");

        assertEquals("PENDING", resultado.get("status"));
        assertEquals("PENDING", item.getStatus());
    }

    @ParameterizedTest(name = "ítem {0} → {1} rechazada")
    @CsvSource({"COMPLETED,IN_PROGRESS", "COMPLETED,PENDING", "PENDING,COMPLETED"})
    @DisplayName("actualizarEstadoItem rechaza transiciones no permitidas")
    void actualizarEstadoItem_transicionInvalida(String desde, String hacia) {
        when(itemOrdenTrabajoRepository.findById(13L)).thenReturn(Optional.of(item(13L, desde)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarEstadoItem(13L, hacia));

        assertTrue(error.getMessage().contains("No se puede pasar"));
        verify(itemOrdenTrabajoRepository, never()).save(any(ItemOrdenTrabajo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("actualizarEstadoItem rechaza un estado desconocido")
    void actualizarEstadoItem_estadoDesconocido() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarEstadoItem(14L, "CANCELLED"));

        assertTrue(error.getMessage().contains("no reconocido"));
        verifyNoInteractions(itemOrdenTrabajoRepository, auditoriaService);
    }

    @Test
    @DisplayName("actualizarEstadoItem repetir el estado actual es idempotente")
    void actualizarEstadoItem_mismoEstado_esIdempotente() {
        when(itemOrdenTrabajoRepository.findById(15L)).thenReturn(Optional.of(item(15L, "IN_PROGRESS")));

        Map<String, Object> resultado = service.actualizarEstadoItem(15L, "IN_PROGRESS");

        assertEquals("IN_PROGRESS", resultado.get("status"));
        verify(itemOrdenTrabajoRepository, never()).save(any(ItemOrdenTrabajo.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    @DisplayName("listar el historial del tablero incluye ENTREGADO como cerrado")
    void estadosCerrados_incluyenEntregado() {
        when(ordenTrabajoRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(
                        List.of(), org.springframework.data.domain.PageRequest.of(0, 10), 0));
        when(ordenTrabajoRepository.count()).thenReturn(0L);
        when(ordenTrabajoRepository.countByStatusIn(List.of("FINALIZADO", "ENTREGADO", "ANULADA")))
                .thenReturn(0L);
        when(ordenTrabajoRepository.countByStatusNotInAndPriorityIgnoreCase(
                List.of("FINALIZADO", "ENTREGADO", "ANULADA"), "URGENTE")).thenReturn(0L);
        when(ordenTrabajoRepository.countByStatus("LISTO_PARA_ENTREGA")).thenReturn(0L);
        when(itemOrdenTrabajoRepository.sumarValorActivo()).thenReturn(BigDecimal.ZERO);

        service.buscarPaginado(0, 10, "historial", null, null, null, null,
                false, false, false, false, "reciente");

        verify(ordenTrabajoRepository).countByStatusIn(List.of("FINALIZADO", "ENTREGADO", "ANULADA"));
    }
}
