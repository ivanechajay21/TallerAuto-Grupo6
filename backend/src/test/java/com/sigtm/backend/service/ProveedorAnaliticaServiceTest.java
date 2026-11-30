package com.sigtm.backend.service;

import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.EvaluacionProveedor;
import com.sigtm.backend.model.PrecioProveedor;
import com.sigtm.backend.model.Producto;
import com.sigtm.backend.model.Proveedor;
import com.sigtm.backend.repository.EvaluacionProveedorRepository;
import com.sigtm.backend.repository.PrecioProveedorRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.ProveedorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de evaluaciones y precios de proveedor.
 */
@ExtendWith(MockitoExtension.class)
class ProveedorAnaliticaServiceTest {

    @Mock private PrecioProveedorRepository prices;
    @Mock private EvaluacionProveedorRepository evaluations;
    @Mock private ProveedorRepository suppliers;
    @Mock private ProductoRepository products;
    @Mock private AuditoriaService audit;

    private ProveedorAnaliticaService service() {
        return new ProveedorAnaliticaService(prices, evaluations, suppliers, products, audit);
    }

    private Proveedor proveedor() {
        return Proveedor.builder().id(2L).businessName("Proveedor").taxId("201").build();
    }

    private EvaluacionProveedor evaluacionExistente(Proveedor supplier) {
        return EvaluacionProveedor.builder()
                .id(8L)
                .supplier(supplier)
                .evaluationDate(LocalDate.of(2026, 1, 1))
                .qualityScore(1).deliveryScore(1).serviceScore(1)
                .build();
    }

    @Test
    void actualizaEvaluacionDelProveedorYAudita() {
        Proveedor supplier = proveedor();
        EvaluacionProveedor existing = evaluacionExistente(supplier);
        when(suppliers.findById(2L)).thenReturn(Optional.of(supplier));
        when(evaluations.findByIdAndSupplierId(8L, 2L)).thenReturn(Optional.of(existing));
        when(evaluations.save(existing)).thenReturn(existing);
        EvaluacionProveedor data = EvaluacionProveedor.builder()
                .evaluationDate(LocalDate.of(2026, 11, 15))
                .qualityScore(4).deliveryScore(5).serviceScore(3)
                .notes("Mejoró la entrega")
                .build();

        EvaluacionProveedor result = service().actualizarEvaluacion(2L, 8L, data);

        assertEquals(4, result.getQualityScore());
        assertEquals(5, result.getDeliveryScore());
        assertEquals(3, result.getServiceScore());
        assertEquals(LocalDate.of(2026, 11, 15), result.getEvaluationDate());
        assertEquals("Mejoró la entrega", result.getNotes());
        assertEquals(supplier, result.getSupplier());
        verify(audit).registrar(eq("UPDATE"), eq("EVALUACION_PROVEEDOR"), eq(8L), any());
    }

    @Test
    void rechazaPuntajeFueraDeRangoAlActualizar() {
        Proveedor supplier = proveedor();
        when(suppliers.findById(2L)).thenReturn(Optional.of(supplier));
        when(evaluations.findByIdAndSupplierId(8L, 2L)).thenReturn(Optional.of(evaluacionExistente(supplier)));
        EvaluacionProveedor data = EvaluacionProveedor.builder()
                .evaluationDate(LocalDate.of(2026, 11, 15))
                .qualityScore(6).deliveryScore(3).serviceScore(3)
                .build();

        assertThrows(IllegalArgumentException.class, () -> service().actualizarEvaluacion(2L, 8L, data));
        verify(evaluations, never()).save(any());
    }

    @Test
    void fallaAlActualizarEvaluacionDeOtroProveedor() {
        when(suppliers.findById(2L)).thenReturn(Optional.of(proveedor()));
        when(evaluations.findByIdAndSupplierId(8L, 2L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().actualizarEvaluacion(2L, 8L,
                EvaluacionProveedor.builder().evaluationDate(LocalDate.now())
                        .qualityScore(3).deliveryScore(3).serviceScore(3).build()));
    }

    @Test
    void eliminaEvaluacionDelProveedorYAudita() {
        Proveedor supplier = proveedor();
        EvaluacionProveedor existing = evaluacionExistente(supplier);
        when(evaluations.findByIdAndSupplierId(8L, 2L)).thenReturn(Optional.of(existing));

        service().eliminarEvaluacion(2L, 8L);

        verify(evaluations).delete(existing);
        verify(audit).registrar(eq("DELETE"), eq("EVALUACION_PROVEEDOR"), eq(8L), any());
    }

    @Test
    void fallaAlEliminarEvaluacionInexistente() {
        when(evaluations.findByIdAndSupplierId(8L, 2L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().eliminarEvaluacion(2L, 8L));
        verify(evaluations, never()).delete(any());
    }

    @Test
    void daDeBajaPrecioDeFormaLogica() {
        PrecioProveedor price = PrecioProveedor.builder()
                .id(9L)
                .product(Producto.builder().id(4L).code("P-4").build())
                .unitPrice(new BigDecimal("12.50"))
                .active(true)
                .build();
        when(prices.findBySupplierIdAndProductId(2L, 4L)).thenReturn(Optional.of(price));

        service().eliminarPrecio(2L, 4L);

        assertFalse(price.getActive());
        verify(prices).save(price);
        verify(audit).registrar(eq("DELETE"), eq("PRECIO_PROVEEDOR"), eq(9L), any());
    }

    @Test
    void fallaAlDarDeBajaPrecioInexistente() {
        when(prices.findBySupplierIdAndProductId(2L, 4L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().eliminarPrecio(2L, 4L));
        verify(prices, never()).save(any());
    }

    @Test
    void guardarPrecioReactivaOfertaInactiva() {
        Proveedor supplier = proveedor();
        Producto product = Producto.builder().id(4L).code("P-4").build();
        PrecioProveedor price = PrecioProveedor.builder()
                .id(9L).supplier(supplier).product(product)
                .unitPrice(new BigDecimal("10.00"))
                .minimumQuantity(1).leadTimeDays(1)
                .validFrom(LocalDate.of(2026, 1, 1))
                .active(false)
                .build();
        when(suppliers.findById(2L)).thenReturn(Optional.of(supplier));
        when(products.findById(4L)).thenReturn(Optional.of(product));
        when(prices.findBySupplierIdAndProductId(2L, 4L)).thenReturn(Optional.of(price));
        when(prices.save(price)).thenReturn(price);
        PrecioProveedor data = PrecioProveedor.builder()
                .unitPrice(new BigDecimal("11.00"))
                .minimumQuantity(2).leadTimeDays(3)
                .validFrom(LocalDate.of(2026, 11, 1))
                .active(false)
                .build();

        PrecioProveedor result = service().guardarPrecio(2L, 4L, data);

        assertTrue(result.getActive());
        assertEquals(new BigDecimal("11.00"), result.getUnitPrice());
        verify(audit).registrar(eq("UPDATE"), eq("PRECIO_PROVEEDOR"), eq(9L), any());
    }
}
