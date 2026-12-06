package com.sigtm.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/** Pruebas de la notificación posterior al autoregistro. */
@ExtendWith(MockitoExtension.class)
class RegistroNotificadorTest {

    @Mock private NotificacionService notificacionService;

    @InjectMocks private RegistroNotificador notificador;

    @Test
    @DisplayName("notifica a administradores y gerentes con el usuario y su rol")
    void notificaNuevaCuenta() {
        notificador.notificarNuevaCuenta("juan", "Mecánico");

        verify(notificacionService).notificarRol(
                eq(List.of("ROLE_ADMIN", "ROLE_MANAGER")),
                eq("USUARIOS"),
                eq("Nueva cuenta pendiente de aprobación"),
                contains("juan"),
                eq("/usuarios"));
    }

    @Test
    @DisplayName("un fallo al notificar no rompe el registro ya confirmado")
    void falloNoSePropaga() {
        doThrow(new RuntimeException("base caída"))
                .when(notificacionService)
                .notificarRol(any(), anyString(), anyString(), anyString(), anyString());

        assertDoesNotThrow(() -> notificador.notificarNuevaCuenta("juan", "Mecánico"));
    }
}
