package com.sigtm.backend.service;

import com.sigtm.backend.dto.CrearOrdenCompraRequest;
import com.sigtm.backend.dto.DevolverCompraRequest;
import com.sigtm.backend.dto.RecepcionarCompraRequest;
import com.sigtm.backend.model.DetalleOrdenCompra;
import com.sigtm.backend.model.NivelAprobacionCompra;
import com.sigtm.backend.model.OrdenCompra;
import com.sigtm.backend.model.Producto;
import com.sigtm.backend.model.Proveedor;
import com.sigtm.backend.repository.OrdenCompraRepository;
import com.sigtm.backend.repository.NivelAprobacionCompraRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.RecepcionCompraRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import com.sigtm.backend.repository.HistorialOrdenCompraRepository;
import com.sigtm.backend.repository.DevolucionCompraRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompraServiceTest {
    @Mock private OrdenCompraRepository ordenCompraRepository;
    @Mock private RecepcionCompraRepository recepcionCompraRepository;
    @Mock private ProveedorService proveedorService;
    @Mock private ProductoRepository productoRepository;
    @Mock private ProductoService productoService;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private AuditoriaService auditoriaService;
    @Mock private HistorialOrdenCompraRepository historialOrdenCompraRepository;
    @Mock private DevolucionCompraRepository devolucionCompraRepository;
    @Mock private NivelAprobacionCompraRepository approvalLevels;
    @Mock private ContratoProveedorService contracts;

    private CompraService service() {
        return new CompraService(ordenCompraRepository, recepcionCompraRepository, proveedorService,
                productoRepository, productoService, usuarioRepository, auditoriaService, historialOrdenCompraRepository,
                devolucionCompraRepository, approvalLevels, contracts);
    }

    @Test
    void creaOrdenPendienteConTotalCalculadoYLineasDeProducto() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").taxId("20123456789").active(true).build();
        Producto producto = Producto.builder().id(9L).name("Filtro de aceite").code("FIL-01").active(true).build();
        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(4L, null, "Compra semanal",
                List.of(new CrearOrdenCompraRequest.Item(9L, 3, new BigDecimal("12.50"))));
        when(proveedorService.obtener(4L)).thenReturn(proveedor);
        when(productoRepository.findById(9L)).thenReturn(Optional.of(producto));
        when(approvalLevels.findByActiveTrueOrderByLevelAsc()).thenReturn(List.of(
                NivelAprobacionCompra.builder().id(1L).level(1).amountFrom(BigDecimal.ZERO)
                        .requiredApprovals(1).requiredRole("ROLE_MANAGER").build()));
        when(contracts.vigente(eq(4L), any(LocalDate.class))).thenReturn(Optional.empty());
        AtomicReference<OrdenCompra> saved = new AtomicReference<>();
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> {
            OrdenCompra order = invocation.getArgument(0);
            order.setId(15L);
            saved.set(order);
            return order;
        });
        when(ordenCompraRepository.findDetailedById(15L)).thenAnswer(invocation -> Optional.of(saved.get()));

        OrdenCompra result = service().crear(request);

        ArgumentCaptor<OrdenCompra> captor = ArgumentCaptor.forClass(OrdenCompra.class);
        verify(ordenCompraRepository).save(captor.capture());
        assertEquals("PENDIENTE_APROBACION", result.getStatus());
        assertEquals(new BigDecimal("37.50"), result.getTotal());
        assertEquals(1, result.getItems().size());
        assertEquals(3, result.getItems().getFirst().getRequestedQuantity());
        verify(auditoriaService).registrar(eq("CREATE"), eq("ORDEN_COMPRA"), eq(15L), contains("Repuestos Perú"));
    }

    @Test
    void actualizaOrdenPendienteDeAprobacionRecalculandoTotalYReemplazandoLineas() {
        Proveedor proveedorAnterior = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Proveedor proveedorNuevo = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").code("FIL-01").active(true).build();
        Producto aceite = Producto.builder().id(10L).name("Aceite 10W-40").code("ACE-01").active(true).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedorAnterior, filtro);
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));
        when(proveedorService.obtener(5L)).thenReturn(proveedorNuevo);
        when(productoRepository.findById(10L)).thenReturn(Optional.of(aceite));
        when(contracts.vigente(eq(5L), any(LocalDate.class))).thenReturn(Optional.empty());
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, LocalDate.now().plusDays(5), "Orden corregida",
                List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        OrdenCompra result = service().actualizarOrden(15L, request);

        assertEquals(new BigDecimal("100.00"), result.getTotal());
        assertEquals(1, result.getItems().size());
        assertEquals(10L, result.getItems().getFirst().getProduct().getId());
        assertEquals(4, result.getItems().getFirst().getRequestedQuantity());
        assertEquals(0, result.getItems().getFirst().getReceivedQuantity());
        assertEquals(5L, result.getSupplier().getId());
        assertEquals("OC-EDICION", result.getCode());
        assertEquals("PENDIENTE_APROBACION", result.getStatus());
        assertEquals("Orden corregida", result.getNotes());
        verify(historialOrdenCompraRepository).save(argThat(evento -> "ACTUALIZACION".equals(evento.getEventType())
                && "PENDIENTE_APROBACION".equals(evento.getNewStatus())));
        verify(auditoriaService).registrar(eq("UPDATE"), eq("ORDEN_COMPRA"), eq(15L), contains("OC-EDICION"));
    }

    @Test
    void rechazaEditarOrdenEnEstadoPendiente() {
        Proveedor proveedor = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto producto = Producto.builder().id(10L).name("Aceite 10W-40").active(true).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedor, producto);
        orden.setStatus("PENDIENTE");
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, null, null,
                List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarOrden(15L, request));
        assertEquals("Solo se pueden editar cotizaciones vigentes u órdenes pendientes de aprobación",
                error.getMessage());
        verify(ordenCompraRepository, never()).save(any());
        verifyNoInteractions(historialOrdenCompraRepository);
    }

    @Test
    void rechazaEditarOrdenAnulada() {
        Proveedor proveedor = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto producto = Producto.builder().id(10L).name("Aceite 10W-40").active(true).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedor, producto);
        orden.setStatus("ANULADA");
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, null, null,
                List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarOrden(15L, request));
        assertEquals("Solo se pueden editar cotizaciones vigentes u órdenes pendientes de aprobación",
                error.getMessage());
        verify(ordenCompraRepository, never()).save(any());
        verifyNoInteractions(historialOrdenCompraRepository);
    }

    @Test
    void actualizaCotizacionVigenteConservandoEstadoYRecalculandoTotal() {
        Proveedor proveedorAnterior = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Proveedor proveedorNuevo = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").code("FIL-01").active(true).build();
        Producto aceite = Producto.builder().id(10L).name("Aceite 10W-40").code("ACE-01").active(true).build();
        OrdenCompra cotizacion = ordenPendienteDeAprobacion(proveedorAnterior, filtro);
        cotizacion.setId(20L);
        cotizacion.setCode("COT-EDICION");
        cotizacion.setStatus("COTIZACION");
        when(ordenCompraRepository.findDetailedById(20L)).thenReturn(Optional.of(cotizacion));
        when(proveedorService.obtener(5L)).thenReturn(proveedorNuevo);
        when(productoRepository.findById(10L)).thenReturn(Optional.of(aceite));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, LocalDate.now().plusDays(7),
                "Oferta corregida", List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        OrdenCompra result = service().actualizarOrden(20L, request);

        assertEquals("COTIZACION", result.getStatus());
        assertEquals(new BigDecimal("100.00"), result.getTotal());
        assertEquals(1, result.getItems().size());
        assertEquals(10L, result.getItems().getFirst().getProduct().getId());
        assertEquals(5L, result.getSupplier().getId());
        assertEquals("Oferta corregida", result.getNotes());
        verify(contracts, never()).vigente(anyLong(), any(LocalDate.class));
        verify(historialOrdenCompraRepository).save(argThat(evento -> "ACTUALIZACION".equals(evento.getEventType())
                && "COTIZACION".equals(evento.getPreviousStatus())
                && "COTIZACION".equals(evento.getNewStatus())));
        verify(auditoriaService).registrar(eq("UPDATE"), eq("COTIZACION"), eq(20L), contains("COT-EDICION"));
    }

    @Test
    void rechazaEditarOrdenRecibida() {
        Proveedor proveedor = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto producto = Producto.builder().id(10L).name("Aceite 10W-40").active(true).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedor, producto);
        orden.setStatus("RECIBIDA");
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, null, null,
                List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        assertThrows(IllegalArgumentException.class, () -> service().actualizarOrden(15L, request));
        verify(ordenCompraRepository, never()).save(any());
    }

    @Test
    void rechazaEditarOrdenConProveedorInactivo() {
        Proveedor proveedorInactivo = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(false).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedorInactivo, null);
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));
        when(proveedorService.obtener(5L)).thenReturn(proveedorInactivo);

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, null, null,
                List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        assertThrows(IllegalArgumentException.class, () -> service().actualizarOrden(15L, request));
        verify(ordenCompraRepository, never()).save(any());
    }

    @Test
    void rechazaEditarOrdenConProductoInactivo() {
        Proveedor proveedor = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto inactivo = Producto.builder().id(10L).name("Aceite 10W-40").active(false).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedor, null);
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));
        when(proveedorService.obtener(5L)).thenReturn(proveedor);
        when(productoRepository.findById(10L)).thenReturn(Optional.of(inactivo));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, null, null,
                List.of(new CrearOrdenCompraRequest.Item(10L, 4, new BigDecimal("25.00"))));

        assertThrows(IllegalArgumentException.class, () -> service().actualizarOrden(15L, request));
        verify(ordenCompraRepository, never()).save(any());
    }

    @Test
    void rechazaEditarOrdenConProductosRepetidos() {
        Proveedor proveedor = Proveedor.builder().id(5L).businessName("Lubricantes SAC").active(true).build();
        Producto producto = Producto.builder().id(10L).name("Aceite 10W-40").active(true).build();
        OrdenCompra orden = ordenPendienteDeAprobacion(proveedor, null);
        when(ordenCompraRepository.findDetailedById(15L)).thenReturn(Optional.of(orden));
        when(proveedorService.obtener(5L)).thenReturn(proveedor);
        when(productoRepository.findById(10L)).thenReturn(Optional.of(producto));

        CrearOrdenCompraRequest request = new CrearOrdenCompraRequest(5L, null, null,
                List.of(new CrearOrdenCompraRequest.Item(10L, 1, new BigDecimal("10.00")),
                        new CrearOrdenCompraRequest.Item(10L, 2, new BigDecimal("10.00"))));

        assertThrows(IllegalArgumentException.class, () -> service().actualizarOrden(15L, request));
        verify(ordenCompraRepository, never()).save(any());
    }

    @Test
    void anulaCotizacionVigenteYRegistraHistorial() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        OrdenCompra cotizacion = OrdenCompra.builder().id(20L).code("COT-ANULAR")
                .supplier(proveedor).status("COTIZACION").issueDate(LocalDate.now())
                .total(new BigDecimal("50.00")).build();
        when(ordenCompraRepository.findDetailedById(20L)).thenReturn(Optional.of(cotizacion));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrdenCompra result = service().anularCotizacion(20L);

        assertEquals("ANULADA", result.getStatus());
        verify(historialOrdenCompraRepository).save(argThat(evento -> "ANULACION".equals(evento.getEventType())
                && "COTIZACION".equals(evento.getPreviousStatus())
                && "ANULADA".equals(evento.getNewStatus())));
        verify(auditoriaService).registrar(eq("UPDATE"), eq("COTIZACION"), eq(20L), contains("COT-ANULAR"));
    }

    @Test
    void rechazaAnularDocumentoQueNoEsCotizacion() {
        OrdenCompra orden = OrdenCompra.builder().id(21L).code("OC-21").status("PENDIENTE")
                .issueDate(LocalDate.now()).total(BigDecimal.TEN).build();
        when(ordenCompraRepository.findDetailedById(21L)).thenReturn(Optional.of(orden));

        assertThrows(IllegalArgumentException.class, () -> service().anularCotizacion(21L));
        verify(ordenCompraRepository, never()).save(any());
        verifyNoInteractions(historialOrdenCompraRepository);
    }

    @Test
    void anularCotizacionEsIdempotenteSiYaEstaAnulada() {
        OrdenCompra cotizacion = OrdenCompra.builder().id(22L).code("COT-22").status("ANULADA")
                .issueDate(LocalDate.now()).total(BigDecimal.TEN).build();
        when(ordenCompraRepository.findDetailedById(22L)).thenReturn(Optional.of(cotizacion));

        OrdenCompra result = service().anularCotizacion(22L);

        assertSame(cotizacion, result);
        assertEquals("ANULADA", result.getStatus());
        verify(ordenCompraRepository, never()).save(any());
        verifyNoInteractions(historialOrdenCompraRepository);
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void anulaOrdenRecibidaRevirtiendoElStockNetoRecibido() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").active(true).build();
        Producto aceite = Producto.builder().id(10L).name("Aceite 10W-40").active(true).build();
        OrdenCompra orden = ordenConLineas("RECIBIDA", proveedor,
                linea(filtro, 5, 5, 0, "12.50"),
                linea(aceite, 3, 3, 1, "25.00"));
        when(ordenCompraRepository.findDetailedById(30L)).thenReturn(Optional.of(orden));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrdenCompra result = service().anular(30L);

        assertEquals("ANULADA", result.getStatus());
        verify(productoService).registrarSalidaDevolucionCompra(9L, 5, new BigDecimal("12.50"), "Anulación OC-ANULAR");
        verify(productoService).registrarSalidaDevolucionCompra(10L, 2, new BigDecimal("25.00"), "Anulación OC-ANULAR");
        // La trazabilidad no se altera: solo cambia el estado.
        assertEquals(5, result.getItems().get(0).getReceivedQuantity());
        assertEquals(0, result.getItems().get(0).getReturnedQuantity());
        assertEquals(3, result.getItems().get(1).getReceivedQuantity());
        assertEquals(1, result.getItems().get(1).getReturnedQuantity());
        verify(historialOrdenCompraRepository).save(argThat(evento -> "ANULACION".equals(evento.getEventType())
                && "RECIBIDA".equals(evento.getPreviousStatus())
                && "ANULADA".equals(evento.getNewStatus())
                && evento.getDetails().contains("reversión de stock")));
        verify(auditoriaService).registrar(eq("UPDATE"), eq("ORDEN_COMPRA"), eq(30L), contains("OC-ANULAR"));
    }

    @Test
    void anulaOrdenParcialRevirtiendoSoloLoRecibido() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").active(true).build();
        OrdenCompra orden = ordenConLineas("PARCIAL", proveedor,
                linea(filtro, 10, 4, 0, "12.50"));
        when(ordenCompraRepository.findDetailedById(30L)).thenReturn(Optional.of(orden));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrdenCompra result = service().anular(30L);

        assertEquals("ANULADA", result.getStatus());
        verify(productoService).registrarSalidaDevolucionCompra(9L, 4, new BigDecimal("12.50"), "Anulación OC-ANULAR");
        verify(productoService, times(1)).registrarSalidaDevolucionCompra(anyLong(), anyInt(), any(), anyString());
        assertEquals(10, result.getItems().getFirst().getRequestedQuantity());
        assertEquals(4, result.getItems().getFirst().getReceivedQuantity());
    }

    @Test
    void anulaOrdenConDevolucionesPreviasRevirtiendoSoloElNeto() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").active(true).build();
        OrdenCompra orden = ordenConLineas("PARCIAL", proveedor,
                linea(filtro, 10, 6, 2, "12.50"));
        when(ordenCompraRepository.findDetailedById(30L)).thenReturn(Optional.of(orden));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service().anular(30L);

        verify(productoService).registrarSalidaDevolucionCompra(9L, 4, new BigDecimal("12.50"), "Anulación OC-ANULAR");
        verify(productoService, times(1)).registrarSalidaDevolucionCompra(anyLong(), anyInt(), any(), anyString());
    }

    @Test
    void noRevierteStockCuandoElNetoRecibidoEsCero() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").active(true).build();
        OrdenCompra orden = ordenConLineas("PARCIAL", proveedor,
                linea(filtro, 5, 2, 2, "12.50"));
        when(ordenCompraRepository.findDetailedById(30L)).thenReturn(Optional.of(orden));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrdenCompra result = service().anular(30L);

        assertEquals("ANULADA", result.getStatus());
        verify(productoService, never()).registrarSalidaDevolucionCompra(anyLong(), anyInt(), any(), anyString());
    }

    @Test
    void anulaOrdenPendienteSinMovimientosDeStock() {
        Proveedor proveedor = Proveedor.builder().id(4L).businessName("Repuestos Perú").active(true).build();
        Producto filtro = Producto.builder().id(9L).name("Filtro de aceite").active(true).build();
        OrdenCompra orden = ordenConLineas("PENDIENTE", proveedor,
                linea(filtro, 5, 0, 0, "12.50"));
        when(ordenCompraRepository.findDetailedById(30L)).thenReturn(Optional.of(orden));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrdenCompra result = service().anular(30L);

        assertEquals("ANULADA", result.getStatus());
        verify(productoService, never()).registrarSalidaDevolucionCompra(anyLong(), anyInt(), any(), anyString());
        verify(historialOrdenCompraRepository).save(argThat(evento -> "ANULACION".equals(evento.getEventType())
                && "PENDIENTE".equals(evento.getPreviousStatus())
                && "ANULADA".equals(evento.getNewStatus())));
    }

    @Test
    void rechazaAnularOrdenYaAnulada() {
        OrdenCompra orden = OrdenCompra.builder().id(31L).code("OC-31").status("ANULADA")
                .issueDate(LocalDate.now()).total(BigDecimal.TEN).build();
        when(ordenCompraRepository.findDetailedById(31L)).thenReturn(Optional.of(orden));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service().anular(31L));

        assertEquals("La orden de compra ya está anulada", error.getMessage());
        verify(ordenCompraRepository, never()).save(any());
        verifyNoInteractions(historialOrdenCompraRepository);
        verify(productoService, never()).registrarSalidaDevolucionCompra(anyLong(), anyInt(), any(), anyString());
    }

    @Test
    void rechazaAnularCotizacionYOrdenRechazada() {
        OrdenCompra cotizacion = OrdenCompra.builder().id(32L).code("COT-32").status("COTIZACION")
                .issueDate(LocalDate.now()).total(BigDecimal.TEN).build();
        OrdenCompra rechazada = OrdenCompra.builder().id(33L).code("OC-33").status("RECHAZADA")
                .issueDate(LocalDate.now()).total(BigDecimal.TEN).build();
        when(ordenCompraRepository.findDetailedById(32L)).thenReturn(Optional.of(cotizacion));
        when(ordenCompraRepository.findDetailedById(33L)).thenReturn(Optional.of(rechazada));

        assertThrows(IllegalArgumentException.class, () -> service().anular(32L));
        assertThrows(IllegalArgumentException.class, () -> service().anular(33L));
        verify(ordenCompraRepository, never()).save(any());
        verifyNoInteractions(historialOrdenCompraRepository, productoService);
    }

    @Test
    void rechazaRecepcionarYDevolverOrdenesAnuladas() {
        OrdenCompra anulada = OrdenCompra.builder().id(34L).code("OC-34").status("ANULADA")
                .issueDate(LocalDate.now()).total(BigDecimal.TEN).build();
        when(ordenCompraRepository.findDetailedById(34L)).thenReturn(Optional.of(anulada));

        RecepcionarCompraRequest recepcion = new RecepcionarCompraRequest(null,
                List.of(new RecepcionarCompraRequest.Item(1L, 1)));
        DevolverCompraRequest devolucion = new DevolverCompraRequest("Defectuoso",
                List.of(new DevolverCompraRequest.Item(1L, 1)));

        assertThrows(IllegalArgumentException.class, () -> service().recepcionar(34L, recepcion));
        assertThrows(IllegalArgumentException.class, () -> service().devolver(34L, devolucion));
        verify(recepcionCompraRepository, never()).save(any());
        verify(devolucionCompraRepository, never()).save(any());
        verify(productoService, never()).registrarEntradaCompra(anyLong(), anyInt(), any(), anyString());
        verify(productoService, never()).registrarSalidaDevolucionCompra(anyLong(), anyInt(), any(), anyString());
    }

    private DetalleOrdenCompra linea(Producto producto, int solicitado, int recibido, int devuelto, String costo) {
        return DetalleOrdenCompra.builder().product(producto)
                .requestedQuantity(solicitado).receivedQuantity(recibido).returnedQuantity(devuelto)
                .unitCost(new BigDecimal(costo)).build();
    }

    private OrdenCompra ordenConLineas(String status, Proveedor proveedor, DetalleOrdenCompra... lineas) {
        OrdenCompra orden = OrdenCompra.builder().id(30L).code("OC-ANULAR")
                .supplier(proveedor).status(status).issueDate(LocalDate.now())
                .total(new BigDecimal("100.00")).build();
        for (DetalleOrdenCompra detalle : lineas) {
            detalle.setPurchaseOrder(orden);
            orden.getItems().add(detalle);
        }
        return orden;
    }

    private OrdenCompra ordenPendienteDeAprobacion(Proveedor proveedor, Producto producto) {
        OrdenCompra orden = OrdenCompra.builder().id(15L).code("OC-EDICION")
                .supplier(proveedor).status("PENDIENTE_APROBACION").issueDate(LocalDate.now())
                .total(new BigDecimal("10.00")).build();
        if (producto != null) {
            orden.getItems().add(DetalleOrdenCompra.builder().purchaseOrder(orden).product(producto)
                    .requestedQuantity(1).receivedQuantity(0).returnedQuantity(0)
                    .unitCost(new BigDecimal("10.00")).build());
        }
        return orden;
    }
}
