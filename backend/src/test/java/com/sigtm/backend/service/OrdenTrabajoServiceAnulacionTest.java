package com.sigtm.backend.service;

import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.model.Cita;
import com.sigtm.backend.model.Factura;
import com.sigtm.backend.model.ItemOrdenTrabajo;
import com.sigtm.backend.model.MovimientoInventario;
import com.sigtm.backend.model.OrdenTrabajo;
import com.sigtm.backend.model.Producto;
import com.sigtm.backend.model.RecepcionVehiculo;
import com.sigtm.backend.model.Usuario;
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
import com.sigtm.backend.security.services.UserDetailsImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * Pruebas unitarias de la anulación de órdenes de trabajo.
 *
 * <p>Cubren la devolución de stock con movimiento de inventario, la liberación de la
 * recepción y la cita, y los rechazos por factura emitida o por estado no anulable.</p>
 */
@ExtendWith(MockitoExtension.class)
class OrdenTrabajoServiceAnulacionTest {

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

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar() {
        UserDetailsImpl principal = new UserDetailsImpl(
                9L, "admin", "admin@taller.pe", "secret", "Ana", "Pérez",
                "ROLE_ADMIN", null, true, 0, List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(
                Usuario.builder().id(9L).username("admin").build()));
    }

    private OrdenTrabajo orden(Long id, String numero, String estado) {
        return OrdenTrabajo.builder()
                .id(id)
                .orderNumber(numero)
                .status(estado)
                .priority("NORMAL")
                .items(List.of())
                .build();
    }

    private Producto producto(Long id, String nombre, int stock) {
        return Producto.builder()
                .id(id)
                .code("P-" + id)
                .name(nombre)
                .purchasePrice(new BigDecimal("25.00"))
                .salePrice(new BigDecimal("40.00"))
                .currentStock(stock)
                .minStock(5)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("anular devuelve el stock de los ítems con producto y deja la orden ANULADA")
    void anular_devuelveStockYLiberaRecepcionYCita() {
        autenticar();

        OrdenTrabajo orden = orden(7L, "OT-000007", "EN_REPARACION");
        Producto repuesto = producto(100L, "Filtro de aceite", 10);
        Producto repuestoBloqueado = producto(100L, "Filtro de aceite", 10);

        ItemOrdenTrabajo itemRepuesto = ItemOrdenTrabajo.builder()
                .id(11L)
                .description("Cambio de filtro")
                .product(repuesto)
                .quantity(2)
                .build();
        ItemOrdenTrabajo itemServicio = ItemOrdenTrabajo.builder()
                .id(12L)
                .description("Mano de obra")
                .quantity(1)
                .build();
        orden.setItems(List.of(itemRepuesto, itemServicio));

        Cita cita = Cita.builder().id(80L).status("IN_PROCESS").build();
        orden.setAppointment(cita);

        RecepcionVehiculo recepcion = RecepcionVehiculo.builder()
                .id(50L)
                .status("CON_ORDEN")
                .workOrder(orden)
                .build();

        when(ordenTrabajoRepository.findById(7L)).thenReturn(Optional.of(orden));
        when(facturaRepository.findByWorkOrderId(7L)).thenReturn(Optional.empty());
        when(productoRepository.findWithLockingById(100L)).thenReturn(Optional.of(repuestoBloqueado));
        when(recepcionVehiculoRepository.findByWorkOrderId(7L)).thenReturn(Optional.of(recepcion));
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.anularOrdenTrabajo(7L);

        assertEquals("ANULADA", resultado.get("status"));
        assertEquals("ANULADA", orden.getStatus());
        assertEquals(12, repuestoBloqueado.getCurrentStock());
        verify(productoRepository).save(repuestoBloqueado);

        ArgumentCaptor<MovimientoInventario> movimiento = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoInventarioRepository).save(movimiento.capture());
        assertEquals("IN", movimiento.getValue().getType());
        assertEquals(2, movimiento.getValue().getQuantity());
        assertEquals("Anulación OT-000007", movimiento.getValue().getReference());
        assertEquals(9L, movimiento.getValue().getUser().getId());

        assertNull(recepcion.getWorkOrder());
        assertEquals("RECIBIDO", recepcion.getStatus());
        verify(recepcionVehiculoRepository).save(recepcion);

        assertEquals("CONFIRMED", cita.getStatus());
        assertNull(orden.getAppointment());
        verify(citaRepository).save(cita);

        verify(auditoriaService).registrar(eq("UPDATE"), eq("ORDEN_TRABAJO"), eq(7L),
                contains("Anulación de la orden OT-000007"));
    }

    @Test
    @DisplayName("anular rechaza la orden si ya tiene una factura emitida")
    void anular_conFactura_lanzaConflicto() {
        OrdenTrabajo orden = orden(8L, "OT-000008", "EN_REPARACION");
        when(ordenTrabajoRepository.findById(8L)).thenReturn(Optional.of(orden));
        when(facturaRepository.findByWorkOrderId(8L))
                .thenReturn(Optional.of(Factura.builder().id(30L).build()));

        DuplicateResourceException ex = assertThrows(DuplicateResourceException.class,
                () -> service.anularOrdenTrabajo(8L));

        assertTrue(ex.getMessage().contains("factura"));
        verify(ordenTrabajoRepository, never()).save(any(OrdenTrabajo.class));
        verifyNoInteractions(productoRepository, movimientoInventarioRepository);
    }

    @ParameterizedTest(name = "anular rechaza la orden en estado {0}")
    @ValueSource(strings = {"FINALIZADO", "ENTREGADO", "ANULADA"})
    void anular_conEstadoNoAnulable_lanzaBadRequest(String estado) {
        OrdenTrabajo orden = orden(9L, "OT-000009", estado);
        when(ordenTrabajoRepository.findById(9L)).thenReturn(Optional.of(orden));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.anularOrdenTrabajo(9L));

        assertTrue(ex.getMessage().contains(estado));
        verify(facturaRepository, never()).findByWorkOrderId(any());
        verify(ordenTrabajoRepository, never()).save(any(OrdenTrabajo.class));
        verifyNoInteractions(productoRepository, movimientoInventarioRepository,
                recepcionVehiculoRepository, citaRepository);
    }

    @Test
    @DisplayName("anular una orden sin repuestos solo cambia el estado a ANULADA")
    void anular_sinItems_dejaEstadoAnulada() {
        OrdenTrabajo orden = orden(10L, "OT-000010", "RECIBIDO");
        when(ordenTrabajoRepository.findById(10L)).thenReturn(Optional.of(orden));
        when(facturaRepository.findByWorkOrderId(10L)).thenReturn(Optional.empty());
        when(recepcionVehiculoRepository.findByWorkOrderId(10L)).thenReturn(Optional.empty());
        when(ordenTrabajoRepository.save(any(OrdenTrabajo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> resultado = service.anularOrdenTrabajo(10L);

        assertEquals("ANULADA", resultado.get("status"));
        assertEquals("ANULADA", orden.getStatus());
        verifyNoInteractions(productoRepository, movimientoInventarioRepository);
        verify(auditoriaService).registrar(eq("UPDATE"), eq("ORDEN_TRABAJO"), eq(10L),
                contains("Anulación de la orden OT-000010"));
    }
}
