package com.sigtm.backend.service;

import com.sigtm.backend.dto.AjusteStockRequest;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.model.Factura;
import com.sigtm.backend.model.ItemOrdenTrabajo;
import com.sigtm.backend.model.OrdenTrabajo;
import com.sigtm.backend.model.Producto;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas del bloqueo del detalle de órdenes cerradas o facturadas.
 *
 * <p>Verifican que agregar, actualizar y eliminar ítems se rechace con 400 cuando la
 * orden está {@code FINALIZADO}, {@code ENTREGADO} o {@code ANULADA}, y con 409 cuando
 * ya existe una factura, sin tocar el stock ni devolverlo dos veces.</p>
 */
@ExtendWith(MockitoExtension.class)
class OrdenTrabajoServiceItemsBloqueadosTest {

    @Mock private OrdenTrabajoRepository ordenTrabajoRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private VehiculoRepository vehiculoRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private ItemOrdenTrabajoRepository itemOrdenTrabajoRepository;
    @Mock private ServicioCatalogoRepository servicioCatalogoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private NotificacionService notificacionService;
    @Mock private AuditoriaService auditoriaService;
    @Mock private ProductoService productoService;
    @Mock private ProductoRepository productoRepository;
    @Mock private MovimientoInventarioRepository movimientoInventarioRepository;
    @Mock private FacturaRepository facturaRepository;
    @Mock private RecepcionVehiculoRepository recepcionVehiculoRepository;

    @InjectMocks
    private OrdenTrabajoService service;

    private OrdenTrabajo orden(Long id, String estado) {
        return OrdenTrabajo.builder()
                .id(id)
                .orderNumber("OT-00000" + id)
                .status(estado)
                .priority("NORMAL")
                .build();
    }

    private Producto producto() {
        return Producto.builder()
                .id(100L)
                .code("P-100")
                .name("Filtro de aceite")
                .purchasePrice(new BigDecimal("25.00"))
                .salePrice(new BigDecimal("40.00"))
                .currentStock(10)
                .active(true)
                .build();
    }

    private ItemOrdenTrabajo item(Long id, OrdenTrabajo orden, Producto producto) {
        return ItemOrdenTrabajo.builder()
                .id(id)
                .description("Cambio de filtro")
                .price(new BigDecimal("40.00"))
                .quantity(2)
                .status("PENDING")
                .workOrder(orden)
                .product(producto)
                .build();
    }

    private ItemOrdenTrabajo nuevoItem() {
        return ItemOrdenTrabajo.builder()
                .description("Nuevo trabajo")
                .quantity(1)
                .price(new BigDecimal("50.00"))
                .build();
    }

    @ParameterizedTest(name = "agregar ítem a orden {0} devuelve 400")
    @ValueSource(strings = {"FINALIZADO", "ENTREGADO", "ANULADA"})
    @DisplayName("agregarItem bloquea órdenes cerradas")
    void agregarItem_ordenCerrada_bloquea(String estado) {
        OrdenTrabajo orden = orden(1L, estado);
        when(ordenTrabajoRepository.findById(1L)).thenReturn(Optional.of(orden));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.agregarItem(1L, null, null, null, nuevoItem()));

        assertTrue(error.getMessage().contains(estado));
        verifyNoInteractions(productoService, facturaRepository, itemOrdenTrabajoRepository);
    }

    @Test
    @DisplayName("agregarItem bloquea una orden con factura emitida (409)")
    void agregarItem_ordenFacturada_bloquea() {
        OrdenTrabajo orden = orden(2L, "EN_REPARACION");
        when(ordenTrabajoRepository.findById(2L)).thenReturn(Optional.of(orden));
        when(facturaRepository.findByWorkOrderId(2L))
                .thenReturn(Optional.of(Factura.builder().id(30L).build()));

        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> service.agregarItem(2L, null, null, null, nuevoItem()));

        assertTrue(error.getMessage().contains("factura"));
        verifyNoInteractions(productoService, itemOrdenTrabajoRepository);
    }

    @ParameterizedTest(name = "actualizar ítem de orden {0} devuelve 400")
    @ValueSource(strings = {"FINALIZADO", "ENTREGADO", "ANULADA"})
    @DisplayName("actualizarItem bloquea órdenes cerradas")
    void actualizarItem_ordenCerrada_bloquea(String estado) {
        OrdenTrabajo orden = orden(3L, estado);
        ItemOrdenTrabajo existente = item(10L, orden, producto());
        when(itemOrdenTrabajoRepository.findById(10L)).thenReturn(Optional.of(existente));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarItem(10L, null, null, null, nuevoItem()));

        assertTrue(error.getMessage().contains(estado));
        verifyNoInteractions(productoService, facturaRepository);
        verify(itemOrdenTrabajoRepository, never()).save(any(ItemOrdenTrabajo.class));
    }

    @Test
    @DisplayName("actualizarItem bloquea una orden con factura emitida (409)")
    void actualizarItem_ordenFacturada_bloquea() {
        OrdenTrabajo orden = orden(4L, "EN_REPARACION");
        ItemOrdenTrabajo existente = item(11L, orden, producto());
        when(itemOrdenTrabajoRepository.findById(11L)).thenReturn(Optional.of(existente));
        when(facturaRepository.findByWorkOrderId(4L))
                .thenReturn(Optional.of(Factura.builder().id(31L).build()));

        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> service.actualizarItem(11L, null, null, null, nuevoItem()));

        assertTrue(error.getMessage().contains("factura"));
        verifyNoInteractions(productoService);
        verify(itemOrdenTrabajoRepository, never()).save(any(ItemOrdenTrabajo.class));
    }

    @ParameterizedTest(name = "eliminar ítem de orden {0} devuelve 400")
    @ValueSource(strings = {"FINALIZADO", "ENTREGADO", "ANULADA"})
    @DisplayName("eliminarItem bloquea órdenes cerradas y no devuelve stock")
    void eliminarItem_ordenCerrada_bloquea(String estado) {
        OrdenTrabajo orden = orden(5L, estado);
        ItemOrdenTrabajo existente = item(12L, orden, producto());
        when(itemOrdenTrabajoRepository.findById(12L)).thenReturn(Optional.of(existente));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.eliminarItem(12L));

        assertTrue(error.getMessage().contains(estado));
        verifyNoInteractions(productoService, facturaRepository);
        verify(itemOrdenTrabajoRepository, never()).delete(any(ItemOrdenTrabajo.class));
    }

    @Test
    @DisplayName("eliminarItem bloquea una orden facturada y no devuelve stock (409)")
    void eliminarItem_ordenFacturada_bloquea() {
        OrdenTrabajo orden = orden(6L, "EN_REPARACION");
        ItemOrdenTrabajo existente = item(13L, orden, producto());
        when(itemOrdenTrabajoRepository.findById(13L)).thenReturn(Optional.of(existente));
        when(facturaRepository.findByWorkOrderId(6L))
                .thenReturn(Optional.of(Factura.builder().id(32L).build()));

        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> service.eliminarItem(13L));

        assertTrue(error.getMessage().contains("factura"));
        verifyNoInteractions(productoService);
        verify(itemOrdenTrabajoRepository, never()).delete(any(ItemOrdenTrabajo.class));
    }

    @Test
    @DisplayName("eliminarItem en una orden abierta devuelve el stock una sola vez")
    void eliminarItem_ordenAbierta_devuelveStockUnaVez() {
        OrdenTrabajo orden = orden(7L, "EN_REPARACION");
        ItemOrdenTrabajo existente = item(14L, orden, producto());
        when(itemOrdenTrabajoRepository.findById(14L)).thenReturn(Optional.of(existente));
        when(facturaRepository.findByWorkOrderId(7L)).thenReturn(Optional.empty());

        service.eliminarItem(14L);

        verify(productoService).aplicarCambioStock(eq(100L), argThat((AjusteStockRequest ajuste) ->
                "IN".equals(ajuste.type()) && Integer.valueOf(2).equals(ajuste.quantity())));
        verify(itemOrdenTrabajoRepository).delete(existente);
        verify(auditoriaService).registrar(eq("DELETE"), eq("ITEM_ORDEN"), eq(14L),
                any(String.class));
    }

    @Test
    @DisplayName("el detalle de una orden abierta sin factura sigue siendo editable")
    void agregarItem_ordenAbiertaSinFactura_permite() {
        OrdenTrabajo orden = orden(8L, "EN_REPARACION");
        when(ordenTrabajoRepository.findById(8L)).thenReturn(Optional.of(orden));
        when(facturaRepository.findByWorkOrderId(8L)).thenReturn(Optional.empty());
        when(itemOrdenTrabajoRepository.save(any(ItemOrdenTrabajo.class)))
                .thenAnswer(invocation -> {
                    ItemOrdenTrabajo guardado = invocation.getArgument(0);
                    guardado.setId(20L);
                    return guardado;
                });

        var resultado = service.agregarItem(8L, null, null, null, nuevoItem());

        assertEquals(20L, resultado.get("id"));
        verify(itemOrdenTrabajoRepository).save(any(ItemOrdenTrabajo.class));
    }
}
