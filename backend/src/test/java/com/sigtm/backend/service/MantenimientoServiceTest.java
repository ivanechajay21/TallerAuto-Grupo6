package com.sigtm.backend.service;

import com.sigtm.backend.repository.TokenResetContrasenaRepository;
import com.sigtm.backend.repository.TokenVerificacionCuentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MantenimientoServiceTest {

    @Mock private TokenResetContrasenaRepository resetRepository;
    @Mock private TokenVerificacionCuentaRepository verificacionRepository;

    private MantenimientoService service;

    @BeforeEach
    void preparar() {
        service = new MantenimientoService(resetRepository, verificacionRepository);
        ReflectionTestUtils.setField(service, "cleanupEnabled", true);
    }

    @Test
    @DisplayName("elimina tokens de recuperación y verificación vencidos")
    void limpiaTokensVencidos() {
        when(resetRepository.deleteByExpiryDateBefore(any(LocalDateTime.class))).thenReturn(3L);
        when(verificacionRepository.deleteByExpiryDateBefore(any(LocalDateTime.class))).thenReturn(2L);

        service.limpiarTokensVencidos();

        verify(resetRepository).deleteByExpiryDateBefore(any(LocalDateTime.class));
        verify(verificacionRepository).deleteByExpiryDateBefore(any(LocalDateTime.class));
    }

    @Test
    @DisplayName("no ejecuta la limpieza si está deshabilitada")
    void respetaConfiguracionDeshabilitada() {
        ReflectionTestUtils.setField(service, "cleanupEnabled", false);

        service.limpiarTokensVencidos();

        verify(resetRepository, never()).deleteByExpiryDateBefore(any(LocalDateTime.class));
        verify(verificacionRepository, never()).deleteByExpiryDateBefore(any(LocalDateTime.class));
    }
}
