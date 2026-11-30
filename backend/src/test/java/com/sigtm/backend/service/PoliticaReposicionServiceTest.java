package com.sigtm.backend.service;

import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.model.PoliticaReposicion;
import com.sigtm.backend.model.Producto;
import com.sigtm.backend.repository.PoliticaReposicionRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.ProveedorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PoliticaReposicionServiceTest {

    @Mock private PoliticaReposicionRepository policies;
    @Mock private ProductoRepository products;
    @Mock private ProveedorRepository suppliers;
    @Mock private AuditoriaService audit;

    private PoliticaReposicionService service() {
        return new PoliticaReposicionService(policies, products, suppliers, audit);
    }

    @Test
    void desactivaUnaPoliticaActiva() {
        PoliticaReposicion policy = politica(7L, true);
        when(policies.findById(7L)).thenReturn(Optional.of(policy));
        when(policies.save(policy)).thenReturn(policy);

        PoliticaReposicion saved = service().cambiarEstado(7L, false);

        assertFalse(saved.getActive());
        verify(audit).registrar(eq("UPDATE"), eq("POLITICA_REPOSICION"), eq(7L), contains("baja"));
    }

    @Test
    void reactivaUnaPoliticaInactiva() {
        PoliticaReposicion policy = politica(7L, false);
        when(policies.findById(7L)).thenReturn(Optional.of(policy));
        when(policies.save(policy)).thenReturn(policy);

        PoliticaReposicion saved = service().cambiarEstado(7L, true);

        assertTrue(saved.getActive());
        verify(audit).registrar(eq("UPDATE"), eq("POLITICA_REPOSICION"), eq(7L), contains("reactivada"));
    }

    @Test
    void laBajaLogicaConservaElRegistroYLoDesactiva() {
        PoliticaReposicion policy = politica(7L, true);
        when(policies.findById(7L)).thenReturn(Optional.of(policy));
        when(policies.save(policy)).thenReturn(policy);

        service().darDeBaja(7L);

        assertFalse(policy.getActive());
        verify(policies).save(policy);
        verify(policies, never()).delete(any());
    }

    @Test
    void fallaAlCambiarEstadoDePoliticaInexistente() {
        when(policies.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().cambiarEstado(99L, false));
        verify(policies, never()).save(any());
    }

    @Test
    void listarSoloDevuelvePoliticasActivas() {
        PoliticaReposicion activa = politica(7L, true);
        when(policies.findByActiveTrue()).thenReturn(List.of(activa));

        var resultado = service().listarDto();

        assertEquals(1, resultado.size());
        assertTrue(resultado.getFirst().active());
        verify(policies).findByActiveTrue();
    }

    private PoliticaReposicion politica(Long id, boolean active) {
        Producto producto = Producto.builder().id(4L).code("ACE-04").name("Aceite")
                .purchasePrice(BigDecimal.TEN).salePrice(BigDecimal.TEN)
                .currentStock(2).minStock(1).active(true).build();
        return PoliticaReposicion.builder().id(id).product(producto)
                .reorderPoint(10).minimumLot(5).targetStock(20).leadTimeDays(3)
                .active(active).build();
    }
}
