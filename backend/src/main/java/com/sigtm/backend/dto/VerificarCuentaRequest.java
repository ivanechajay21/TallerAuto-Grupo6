package com.sigtm.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Token que confirma la propiedad del correo electrónico tras el autoregistro.
 *
 * @param token token recibido en el enlace de verificación
 */
public record VerificarCuentaRequest(
        @NotBlank(message = "El token de verificación es obligatorio")
        String token
) {
}
