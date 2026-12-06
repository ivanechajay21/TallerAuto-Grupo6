package com.sigtm.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Envía la notificación interna de una cuenta recién autoregistrada.
 *
 * <p>Se ejecuta en una transacción independiente porque se invoca después del
 * commit del registro: la cuenta ya existe y un fallo al notificar no debe
 * revertirla.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RegistroNotificador {

    private final NotificacionService notificacionService;

    /**
     * Notifica a administradores y gerentes que se creó una cuenta pendiente de aprobación.
     *
     * @param username         nombre de usuario registrado
     * @param roleDescription  descripción legible del rol solicitado
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notificarNuevaCuenta(String username, String roleDescription) {
        try {
            notificacionService.notificarRol(
                    List.of("ROLE_ADMIN", "ROLE_MANAGER"),
                    "USUARIOS",
                    "Nueva cuenta pendiente de aprobación",
                    "El usuario " + username + " solicitó una cuenta con el rol "
                            + roleDescription + ". Revisa su correo y actívala desde Usuarios.",
                    "/usuarios");
        } catch (RuntimeException ex) {
            log.warn("No se pudo notificar el autoregistro de {}: {}", username, ex.getMessage());
        }
    }
}
