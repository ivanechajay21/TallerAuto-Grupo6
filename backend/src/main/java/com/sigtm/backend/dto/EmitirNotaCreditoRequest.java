package com.sigtm.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos para emitir una nota de crédito que anula un comprobante pagado.
 *
 * @param reason motivo de la anulación; es obligatorio y admite hasta 500 caracteres
 */
public record EmitirNotaCreditoRequest(
        @NotBlank(message = "El motivo de la nota de crédito es obligatorio")
        @Size(max = 500, message = "El motivo no puede superar los 500 caracteres")
        String reason) {
}
