package com.sigtm.backend.service;

import com.sigtm.backend.repository.TokenResetContrasenaRepository;
import com.sigtm.backend.repository.TokenVerificacionCuentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Tareas programadas de mantenimiento interno.
 *
 * <p>Elimina los tokens de recuperación de contraseña y de verificación de cuenta que ya
 * expiraron. Es una tarea idempotente y segura de ejecutar varias veces.</p>
 *
 * <p>En Render Free el servicio puede estar dormido a la hora programada; en ese entorno
 * conviene disparar la limpieza desde un cron externo o usar un plan siempre activo.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MantenimientoService {

    private final TokenResetContrasenaRepository tokenResetRepository;
    private final TokenVerificacionCuentaRepository tokenVerificacionRepository;

    @Value("${app.maintenance.cleanup-enabled:true}")
    private boolean cleanupEnabled;

    /**
     * Limpia tokens vencidos todos los días a las 03:30.
     *
     * <p>La expresión puede cambiarse con {@code MAINTENANCE_CLEANUP_CRON}.</p>
     */
    @Scheduled(cron = "${app.maintenance.cleanup-cron:0 30 3 * * *}")
    @Transactional
    public void limpiarTokensVencidos() {
        if (!cleanupEnabled) {
            log.debug("Limpieza de tokens deshabilitada por configuración");
            return;
        }

        LocalDateTime ahora = LocalDateTime.now();
        long reset = tokenResetRepository.deleteByExpiryDateBefore(ahora);
        long verificacion = tokenVerificacionRepository.deleteByExpiryDateBefore(ahora);

        if (reset > 0 || verificacion > 0) {
            log.info("Limpieza de tokens: {} de recuperación y {} de verificación eliminados",
                    reset, verificacion);
        }
    }
}
