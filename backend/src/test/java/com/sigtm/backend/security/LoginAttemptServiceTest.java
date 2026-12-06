package com.sigtm.backend.security;

import com.sigtm.backend.exception.TooManyRequestsException;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {

    @Test
    void bloqueaElSextoIntentoFallidoDesdeLaMismaIp() {
        LoginAttemptService service = new LoginAttemptService();

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> service.checkLoginAllowed("usuario", "10.0.0.1"));
            service.recordLoginFailure("usuario", "10.0.0.1");
        }

        TooManyRequestsException error = assertThrows(TooManyRequestsException.class,
                () -> service.checkLoginAllowed("usuario", "10.0.0.1"));
        assertTrue(error.getMessage().contains("minuto"));
    }

    @Test
    void noBloqueaLaCuentaParaOtrasIpTrasCincoFallos() {
        LoginAttemptService service = new LoginAttemptService();

        for (int i = 0; i < 5; i++) {
            service.recordLoginFailure("admin", "198.51.100.1");
        }

        assertThrows(TooManyRequestsException.class,
                () -> service.checkLoginAllowed("admin", "198.51.100.1"));
        assertDoesNotThrow(() -> service.checkLoginAllowed("admin", "198.51.100.2"));
    }

    @Test
    void bloqueaLaCuentaTrasMuchosFallosDistribuidosEntreIp() {
        LoginAttemptService service = new LoginAttemptService();

        for (int i = 0; i < 100; i++) {
            service.recordLoginFailure("admin", "198.51.100." + i);
        }

        assertThrows(TooManyRequestsException.class,
                () -> service.checkLoginAllowed("admin", "203.0.113.1"));
    }

    @Test
    void informaCuantosIntentosQuedanAntesDelBloqueo() {
        LoginAttemptService service = new LoginAttemptService();

        assertEquals(4, service.recordLoginFailure("usuario", "10.0.0.1"));
        assertEquals(3, service.recordLoginFailure("usuario", "10.0.0.1"));
        assertEquals(2, service.recordLoginFailure("usuario", "10.0.0.1"));
        assertEquals(1, service.recordLoginFailure("usuario", "10.0.0.1"));
        assertEquals(0, service.recordLoginFailure("usuario", "10.0.0.1"));
    }

    @Test
    void unInicioDeSesionCorrectoLimpiaLosIntentosFallidos() {
        LoginAttemptService service = new LoginAttemptService();
        service.recordLoginFailure("usuario", "10.0.0.1");
        service.recordLoginSuccess("usuario", "10.0.0.1");

        assertDoesNotThrow(() -> service.checkLoginAllowed("usuario", "10.0.0.1"));
    }

    @Test
    void bloqueaLaIpAunqueSePruebenMuchosUsuariosDistintos() {
        LoginAttemptService service = new LoginAttemptService();
        String ip = "203.0.113.10";

        for (int i = 0; i < 30; i++) {
            service.recordLoginFailure("usuario" + i, ip);
        }

        TooManyRequestsException error = assertThrows(TooManyRequestsException.class,
                () -> service.checkLoginAllowed("otro-usuario", ip));
        assertTrue(error.getMessage().contains("minuto"));
        assertDoesNotThrow(() -> service.checkLoginAllowed("otro-usuario", "203.0.113.11"));
    }

    @Test
    void unInicioCorrectoNoReiniciaElContadorDeLaIp() {
        LoginAttemptService service = new LoginAttemptService();
        String ip = "203.0.113.20";

        for (int i = 0; i < 29; i++) {
            service.recordLoginFailure("usuario" + i, ip);
        }
        service.recordLoginSuccess("usuario-valido", ip);

        // El fallo restante debe completar el límite de la IP.
        service.recordLoginFailure("otro-usuario", ip);
        assertThrows(TooManyRequestsException.class,
                () -> service.checkLoginAllowed("nuevo-usuario", ip));
    }

    @Test
    void elBloqueoProgresivoDuplicaLaEsperaHastaCuatroHoras() {
        assertEquals(Duration.ofMinutes(15), LoginAttemptService.duracionBloqueo(1));
        assertEquals(Duration.ofMinutes(30), LoginAttemptService.duracionBloqueo(2));
        assertEquals(Duration.ofMinutes(60), LoginAttemptService.duracionBloqueo(3));
        assertEquals(Duration.ofMinutes(120), LoginAttemptService.duracionBloqueo(4));
        assertEquals(Duration.ofHours(4), LoginAttemptService.duracionBloqueo(5));
        assertEquals(Duration.ofHours(4), LoginAttemptService.duracionBloqueo(20));
    }
}
