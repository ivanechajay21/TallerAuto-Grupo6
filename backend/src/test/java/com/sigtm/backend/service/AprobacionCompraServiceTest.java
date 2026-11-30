package com.sigtm.backend.service;

import com.sigtm.backend.model.*;
import com.sigtm.backend.exception.DuplicateResourceException;
import com.sigtm.backend.exception.ResourceNotFoundException;
import com.sigtm.backend.repository.*;
import com.sigtm.backend.security.services.UserDetailsImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AprobacionCompraServiceTest {
    @Mock private NivelAprobacionCompraRepository levels;
    @Mock private AprobacionOrdenCompraRepository decisions;
    @Mock private OrdenCompraRepository orders;
    @Mock private AuditoriaService audit;

    private AprobacionCompraService service() { return new AprobacionCompraService(levels, decisions, orders, audit); }

    @BeforeEach
    void authenticatedAsManager() {
        UserDetailsImpl user = new UserDetailsImpl(1L, "manager", "manager@sigtm.test", "hash",
                "Manager", "Test", "ROLE_MANAGER", null, true, 0,
                List.of(new SimpleGrantedAuthority("ROLE_MANAGER")));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void apruebaOrdenAlCumplirNumeroDeAprobaciones() {
        OrdenCompra order = OrdenCompra.builder().id(4L).status("PENDIENTE_APROBACION").total(BigDecimal.TEN).build();
        NivelAprobacionCompra level = NivelAprobacionCompra.builder().id(2L).level(1).requiredApprovals(1).amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").build();
        when(orders.findDetailedById(4L)).thenReturn(Optional.of(order));
        when(levels.findById(2L)).thenReturn(Optional.of(level));
        when(levels.findByActiveTrueOrderByLevelAsc()).thenReturn(List.of(level));
        when(decisions.save(any())).thenAnswer(i -> i.getArgument(0));
        when(decisions.countByPurchaseOrderIdAndLevelIdAndDecision(4L, 2L, "APROBADA")).thenReturn(1L);
        when(orders.save(order)).thenReturn(order);

        service().decidir(4L, 2L, "APROBADA", "Correcto");

        assertEquals("PENDIENTE", order.getStatus());
        verify(audit).registrar(eq("UPDATE"), eq("ORDEN_COMPRA"), eq(4L), contains("APROBADA"));
    }

    @Test
    void rechazaOrdenCuandoLaDecisionEsNegativa() {
        OrdenCompra order = OrdenCompra.builder().id(4L).status("PENDIENTE_APROBACION").total(BigDecimal.TEN).build();
        NivelAprobacionCompra level = NivelAprobacionCompra.builder().id(2L).level(1).requiredApprovals(2).amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").build();
        when(orders.findDetailedById(4L)).thenReturn(Optional.of(order));
        when(levels.findById(2L)).thenReturn(Optional.of(level));
        when(decisions.save(any())).thenAnswer(i -> i.getArgument(0));
        when(orders.save(order)).thenReturn(order);

        service().decidir(4L, 2L, "RECHAZADA", "Excede presupuesto");

        assertEquals("RECHAZADA", order.getStatus());
    }

    @Test
    void rechazaNivelCuyoRolNoCoincide() {
        OrdenCompra order = OrdenCompra.builder().id(4L).status("PENDIENTE_APROBACION").total(BigDecimal.TEN).build();
        NivelAprobacionCompra level = NivelAprobacionCompra.builder().id(2L).level(1)
                .requiredApprovals(1).amountFrom(BigDecimal.ZERO).requiredRole("ROLE_ADMIN").build();
        when(orders.findDetailedById(4L)).thenReturn(Optional.of(order));
        when(levels.findById(2L)).thenReturn(Optional.of(level));

        assertThrows(IllegalArgumentException.class, () -> service().decidir(4L, 2L, "APROBADA", null));
        verify(decisions, never()).save(any());
    }

    @Test
    void impideVotarDosVecesEnElMismoNivel() {
        OrdenCompra order = OrdenCompra.builder().id(4L).status("PENDIENTE_APROBACION").total(BigDecimal.TEN).build();
        NivelAprobacionCompra level = NivelAprobacionCompra.builder().id(2L).level(1)
                .requiredApprovals(1).amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").build();
        when(orders.findDetailedById(4L)).thenReturn(Optional.of(order));
        when(levels.findById(2L)).thenReturn(Optional.of(level));
        when(decisions.existsByPurchaseOrderIdAndLevelIdAndCreatedBy(4L, 2L, "manager")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service().decidir(4L, 2L, "APROBADA", null));
        verify(decisions, never()).save(any());
    }

    @Test
    void noAceptaDecisionDesconocida() {
        OrdenCompra order = OrdenCompra.builder().id(4L).status("PENDIENTE_APROBACION").build();
        NivelAprobacionCompra level = NivelAprobacionCompra.builder().id(2L).level(1).requiredApprovals(1).amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").build();
        when(orders.findDetailedById(4L)).thenReturn(Optional.of(order));
        when(levels.findById(2L)).thenReturn(Optional.of(level));

        assertThrows(IllegalArgumentException.class, () -> service().decidir(4L, 2L, "DUDOSA", null));
        verify(decisions, never()).save(any());
    }

    @Test
    void actualizaNivelExistenteConNuevosDatos() {
        NivelAprobacionCompra existente = nivel(2L, 1);
        NivelAprobacionCompra datos = NivelAprobacionCompra.builder().level(3)
                .amountFrom(new BigDecimal("100.00")).amountTo(new BigDecimal("500.00"))
                .requiredRole("ROLE_ADMIN").requiredApprovals(2).active(true).build();
        when(levels.findById(2L)).thenReturn(Optional.of(existente));
        when(levels.findByLevel(3)).thenReturn(Optional.of(existente));
        when(levels.save(existente)).thenReturn(existente);

        NivelAprobacionCompra saved = service().actualizarNivel(2L, datos);

        assertEquals(3, saved.getLevel());
        assertEquals(new BigDecimal("100.00"), saved.getAmountFrom());
        assertEquals(new BigDecimal("500.00"), saved.getAmountTo());
        assertEquals("ROLE_ADMIN", saved.getRequiredRole());
        assertEquals(2, saved.getRequiredApprovals());
        verify(audit).registrar(eq("UPDATE"), eq("NIVEL_APROBACION"), eq(2L), contains("Nivel 3"));
    }

    @Test
    void rechazaNivelDuplicadoAlActualizar() {
        NivelAprobacionCompra existente = nivel(2L, 1);
        NivelAprobacionCompra otro = nivel(9L, 2);
        NivelAprobacionCompra datos = NivelAprobacionCompra.builder().level(2)
                .amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").requiredApprovals(1).build();
        when(levels.findById(2L)).thenReturn(Optional.of(existente));
        when(levels.findByLevel(2)).thenReturn(Optional.of(otro));

        assertThrows(DuplicateResourceException.class, () -> service().actualizarNivel(2L, datos));
        verify(levels, never()).save(any());
    }

    @Test
    void rechazaRangoDeMontosInvalidoAlActualizar() {
        NivelAprobacionCompra existente = nivel(2L, 1);
        NivelAprobacionCompra datos = NivelAprobacionCompra.builder().level(1)
                .amountFrom(new BigDecimal("500.00")).amountTo(new BigDecimal("100.00"))
                .requiredRole("ROLE_MANAGER").requiredApprovals(1).build();
        when(levels.findById(2L)).thenReturn(Optional.of(existente));

        assertThrows(IllegalArgumentException.class, () -> service().actualizarNivel(2L, datos));
        verify(levels, never()).save(any());
    }

    @Test
    void rechazaNivelSinAprobacionesAlActualizar() {
        NivelAprobacionCompra existente = nivel(2L, 1);
        NivelAprobacionCompra datos = NivelAprobacionCompra.builder().level(1)
                .amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").requiredApprovals(0).build();
        when(levels.findById(2L)).thenReturn(Optional.of(existente));

        assertThrows(IllegalArgumentException.class, () -> service().actualizarNivel(2L, datos));
        verify(levels, never()).save(any());
    }

    @Test
    void fallaAlActualizarNivelInexistente() {
        NivelAprobacionCompra datos = NivelAprobacionCompra.builder().level(1)
                .amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER").requiredApprovals(1).build();
        when(levels.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().actualizarNivel(99L, datos));
        verify(levels, never()).save(any());
    }

    @Test
    void activaYDesactivaUnNivel() {
        NivelAprobacionCompra level = nivel(2L, 1);
        when(levels.findById(2L)).thenReturn(Optional.of(level));
        when(levels.save(level)).thenReturn(level);

        assertFalse(service().cambiarEstadoNivel(2L, false).getActive());
        assertTrue(service().cambiarEstadoNivel(2L, true).getActive());

        verify(audit).registrar(eq("UPDATE"), eq("NIVEL_APROBACION"), eq(2L), contains(" desactivado"));
        verify(audit).registrar(eq("UPDATE"), eq("NIVEL_APROBACION"), eq(2L), contains(" activado"));
    }

    @Test
    void fallaAlCambiarEstadoDeNivelInexistente() {
        when(levels.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service().cambiarEstadoNivel(99L, false));
        verify(levels, never()).save(any());
    }

    @Test
    void listarNivelesIncluyeInactivosOrdenadosPorNivel() {
        NivelAprobacionCompra primero = nivel(1L, 1);
        NivelAprobacionCompra segundo = nivel(2L, 2);
        segundo.setActive(false);
        when(levels.findAllByOrderByLevelAsc()).thenReturn(List.of(primero, segundo));

        List<NivelAprobacionCompra> resultado = service().niveles();

        assertEquals(2, resultado.size());
        assertFalse(resultado.get(1).getActive());
        verify(levels).findAllByOrderByLevelAsc();
    }

    private NivelAprobacionCompra nivel(Long id, int numero) {
        return NivelAprobacionCompra.builder().id(id).level(numero)
                .amountFrom(BigDecimal.ZERO).requiredRole("ROLE_MANAGER")
                .requiredApprovals(1).active(true).build();
    }
}
