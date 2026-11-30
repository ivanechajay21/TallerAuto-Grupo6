package com.sigtm.backend.service;

import com.sigtm.backend.dto.CrearSolicitudCompraRequest;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.DetalleSolicitudCompra;
import com.sigtm.backend.model.PoliticaReposicion;
import com.sigtm.backend.model.Producto;
import com.sigtm.backend.model.SolicitudCompra;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.PoliticaReposicionRepository;
import com.sigtm.backend.repository.HistorialSolicitudCompraRepository;
import com.sigtm.backend.repository.SolicitudCompraRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReposicionServiceTest {
    @Mock private ProductoRepository productoRepository;
    @Mock private SolicitudCompraRepository solicitudRepository;
    @Mock private HistorialSolicitudCompraRepository historialRepository;
    @Mock private PoliticaReposicionRepository politicaRepository;
    @Mock private AuditoriaService auditoriaService;
    @Mock private CompraService compraService;

    private ReposicionService service() {
        return new ReposicionService(productoRepository, solicitudRepository, historialRepository,
                politicaRepository, auditoriaService, compraService);
    }

    @Test
    void sugiereReposicionParaProductosEnStockMinimo() {
        Producto bajo = producto(1L, "ACE-01", 2, 5);
        Producto suficiente = producto(2L, "FIL-01", 9, 5);
        when(productoRepository.findByActiveTrue()).thenReturn(List.of(bajo, suficiente));

        var sugerencias = service().sugerencias();

        assertEquals(1, sugerencias.size());
        assertEquals(1L, sugerencias.getFirst().get("productId"));
        assertEquals(8, sugerencias.getFirst().get("suggestedQuantity"));
    }

    @Test
    void aplicaPoliticaDeReposicionConLoteYStockObjetivo() {
        Producto producto = producto(4L, "ACE-04", 4, 2);
        PoliticaReposicion policy = PoliticaReposicion.builder()
                .product(producto).reorderPoint(10).minimumLot(5).targetStock(20).leadTimeDays(3).active(true).build();
        when(productoRepository.findByActiveTrue()).thenReturn(List.of(producto));
        when(politicaRepository.findByProductId(4L)).thenReturn(Optional.of(policy));

        var sugerencias = service().sugerencias();

        assertEquals(1, sugerencias.size());
        assertEquals(20, sugerencias.getFirst().get("suggestedQuantity"));
        assertEquals(true, sugerencias.getFirst().get("policyApplied"));
        assertEquals(3, sugerencias.getFirst().get("leadTimeDays"));
    }

    @Test
    void ignoraUnaPoliticaInactivaAlCalcularSugerencias() {
        Producto producto = producto(4L, "ACE-04", 2, 5);
        PoliticaReposicion policy = PoliticaReposicion.builder()
                .product(producto).reorderPoint(10).minimumLot(5).targetStock(20)
                .leadTimeDays(3).active(false).build();
        when(productoRepository.findByActiveTrue()).thenReturn(List.of(producto));
        when(politicaRepository.findByProductId(4L)).thenReturn(Optional.of(policy));

        var sugerencias = service().sugerencias();

        assertEquals(1, sugerencias.size());
        assertEquals(8, sugerencias.getFirst().get("suggestedQuantity"));
        assertEquals(false, sugerencias.getFirst().get("policyApplied"));
    }

    @Test
    void creaSolicitudConLineasYAuditoria() {
        Producto producto = producto(3L, "BUJ-01", 1, 4);
        when(productoRepository.findById(3L)).thenReturn(Optional.of(producto));
        when(solicitudRepository.save(any(SolicitudCompra.class))).thenAnswer(i -> {
            SolicitudCompra solicitud = i.getArgument(0);
            solicitud.setId(7L);
            return solicitud;
        });

        SolicitudCompra creada = service().crear(new CrearSolicitudCompraRequest("Urgente",
                List.of(new CrearSolicitudCompraRequest.Item(3L, 6))));

        assertEquals("PENDIENTE", creada.getStatus());
        assertEquals(1, creada.getItems().size());
        assertEquals(6, creada.getItems().getFirst().getQuantity());
        verify(auditoriaService).registrar(eq("CREATE"), eq("SOLICITUD_COMPRA"), eq(7L), contains("SC-"));
    }

    @Test
    void rechazaProductoRepetidoEnSolicitud() {
        Producto producto = producto(3L, "BUJ-01", 1, 4);
        when(productoRepository.findById(3L)).thenReturn(Optional.of(producto));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service().crear(
                new CrearSolicitudCompraRequest(null, List.of(
                        new CrearSolicitudCompraRequest.Item(3L, 1),
                        new CrearSolicitudCompraRequest.Item(3L, 2)))));

        assertTrue(error.getMessage().contains("repetido"));
        verify(solicitudRepository, never()).save(any());
    }

    @Test
    void fallaSiProductoDeSolicitudNoExiste() {
        when(productoRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().crear(
                new CrearSolicitudCompraRequest(null, List.of(new CrearSolicitudCompraRequest.Item(9L, 1)))));
    }

    @Test
    void apruebaSolicitudPendienteYGuardaHistorial() {
        SolicitudCompra solicitud = SolicitudCompra.builder().id(12L).code("SC-12").status("PENDIENTE").build();
        when(solicitudRepository.findById(12L)).thenReturn(Optional.of(solicitud));
        when(solicitudRepository.save(solicitud)).thenReturn(solicitud);

        SolicitudCompra actualizada = service().cambiarEstado(12L, "APROBADA", "Stock crítico");

        assertEquals("APROBADA", actualizada.getStatus());
        verify(historialRepository).save(argThat(h -> "PENDIENTE".equals(h.getPreviousStatus())
                && "APROBADA".equals(h.getNewStatus()) && "Stock crítico".equals(h.getComment())));
        verify(auditoriaService).registrar(eq("UPDATE"), eq("SOLICITUD_COMPRA"), eq(12L), contains("aprobada"));
    }

    @Test
    void actualizaSolicitudPendienteReemplazandoLineas() {
        Producto anterior = producto(1L, "ACE-01", 3, 5);
        Producto nuevo = producto(2L, "FIL-02", 1, 4);
        DetalleSolicitudCompra lineaAnterior = DetalleSolicitudCompra.builder()
                .product(anterior).quantity(2).build();
        SolicitudCompra solicitud = SolicitudCompra.builder()
                .id(15L).code("SC-15").status("PENDIENTE").notes("Nota anterior")
                .items(new ArrayList<>(List.of(lineaAnterior))).build();
        when(solicitudRepository.findById(15L)).thenReturn(Optional.of(solicitud));
        when(productoRepository.findById(2L)).thenReturn(Optional.of(nuevo));
        when(solicitudRepository.saveAndFlush(solicitud)).thenReturn(solicitud);

        SolicitudCompra actualizada = service().actualizarSolicitud(15L,
                new CrearSolicitudCompraRequest("  Nota nueva  ",
                        List.of(new CrearSolicitudCompraRequest.Item(2L, 7))));

        assertEquals("Nota nueva", actualizada.getNotes());
        assertEquals(1, actualizada.getItems().size());
        assertEquals(2L, actualizada.getItems().getFirst().getProduct().getId().longValue());
        assertEquals(7, actualizada.getItems().getFirst().getQuantity().intValue());
        verify(historialRepository).save(argThat(h -> "PENDIENTE".equals(h.getPreviousStatus())
                && "ACTUALIZACION".equals(h.getNewStatus())));
        verify(auditoriaService).registrar(eq("UPDATE"), eq("SOLICITUD_COMPRA"), eq(15L), contains("actualizada"));
    }

    @Test
    void rechazaEdicionDeSolicitudAprobada() {
        assertRechazaEdicionEnEstado("APROBADA");
    }

    @Test
    void rechazaEdicionDeSolicitudConvertida() {
        assertRechazaEdicionEnEstado("CONVERTIDA");
    }

    @Test
    void rechazaProductoRepetidoAlEditarSolicitud() {
        SolicitudCompra solicitud = SolicitudCompra.builder()
                .id(16L).code("SC-16").status("PENDIENTE").build();
        when(solicitudRepository.findById(16L)).thenReturn(Optional.of(solicitud));
        when(productoRepository.findById(3L)).thenReturn(Optional.of(producto(3L, "BUJ-01", 1, 4)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarSolicitud(16L, new CrearSolicitudCompraRequest(null, List.of(
                        new CrearSolicitudCompraRequest.Item(3L, 1),
                        new CrearSolicitudCompraRequest.Item(3L, 2)))));

        assertTrue(error.getMessage().contains("repetido"));
        verify(solicitudRepository, never()).saveAndFlush(any());
    }

    @Test
    void rechazaProductoInactivoAlEditarSolicitud() {
        SolicitudCompra solicitud = SolicitudCompra.builder()
                .id(17L).code("SC-17").status("PENDIENTE").build();
        Producto inactivo = producto(4L, "OLD-01", 0, 1);
        inactivo.setActive(false);
        when(solicitudRepository.findById(17L)).thenReturn(Optional.of(solicitud));
        when(productoRepository.findById(4L)).thenReturn(Optional.of(inactivo));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarSolicitud(17L, new CrearSolicitudCompraRequest(null,
                        List.of(new CrearSolicitudCompraRequest.Item(4L, 3)))));

        assertTrue(error.getMessage().contains("inactivo"));
        verify(solicitudRepository, never()).saveAndFlush(any());
    }

    @Test
    void fallaAlEditarSolicitudInexistente() {
        when(solicitudRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().actualizarSolicitud(99L,
                new CrearSolicitudCompraRequest(null, List.of(new CrearSolicitudCompraRequest.Item(1L, 1)))));
    }

    private void assertRechazaEdicionEnEstado(String estado) {
        SolicitudCompra solicitud = SolicitudCompra.builder()
                .id(18L).code("SC-18").status(estado).build();
        when(solicitudRepository.findById(18L)).thenReturn(Optional.of(solicitud));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service().actualizarSolicitud(18L, new CrearSolicitudCompraRequest(null,
                        List.of(new CrearSolicitudCompraRequest.Item(1L, 1)))));

        assertTrue(error.getMessage().contains("PENDIENTE"));
        verify(solicitudRepository, never()).saveAndFlush(any());
    }

    private Producto producto(Long id, String code, int stock, int minimo) {
        return Producto.builder().id(id).code(code).name(code).purchasePrice(BigDecimal.ONE)
                .salePrice(BigDecimal.TEN).currentStock(stock).minStock(minimo).active(true).build();
    }
}
