package com.sigtm.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/**
 * Datos editables de un plan de compra en borrador.
 *
 * <p>El período, las notas y las líneas pueden reemplazarse mientras el plan no
 * haya sido convertido en solicitud. Cada línea identifica el producto y la
 * cantidad sugerida; el resto de datos de planificación (stock y pronóstico) los
 * recalcula el servicio.</p>
 *
 * @param period período del plan con formato {@code AAAA-MM}
 * @param notes  notas libres del plan; puede ser {@code null}
 * @param items  líneas que reemplazarán a las actuales; debe contener al menos una
 */
public record ActualizarPlanCompraRequest(
        @NotBlank @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "El período debe tener formato AAAA-MM") String period,
        @Size(max = 500) String notes,
        @NotEmpty @Valid List<Item> items) {

    /**
     * Línea editable del plan.
     *
     * @param productId         identificador del producto activo
     * @param suggestedQuantity cantidad sugerida, mayor que cero
     */
    public record Item(@NotNull Long productId, @NotNull @Min(1) Integer suggestedQuantity) {
    }
}
