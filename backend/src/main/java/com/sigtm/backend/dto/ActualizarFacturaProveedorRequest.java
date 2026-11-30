package com.sigtm.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos editables de una factura de proveedor pendiente de pago.
 *
 * <p>La orden de compra asociada no forma parte del DTO: una vez registrada la
 * factura no puede cambiarse de orden. El servicio solo permite aplicar estos
 * cambios mientras la factura esté {@code PENDIENTE} y no tenga pagos.</p>
 *
 * @param number    número del comprobante, obligatorio y único
 * @param issueDate fecha de emisión, obligatoria
 * @param dueDate   fecha de vencimiento, obligatoria y no anterior a la emisión
 * @param total     importe total de la factura, mayor a cero
 */
public record ActualizarFacturaProveedorRequest(
        @NotBlank @Size(max = 50) String number,
        @NotNull LocalDate issueDate,
        @NotNull LocalDate dueDate,
        @NotNull @DecimalMin("0.01") BigDecimal total) {
}
