package com.sigtm.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Petición de actualización de los datos de inspección de una recepción de vehículo.
 *
 * <p>Política de edición (parcial tolerante): todos los campos son opcionales. Un campo
 * enviado como {@code null} conserva el valor actual de la recepción; un valor no nulo lo
 * reemplaza, y una cadena vacía lo limpia. La lista {@code accessories} sigue la misma
 * regla: {@code null} conserva los accesorios actuales, una lista vacía los borra y una
 * lista con elementos los reemplaza por el nuevo conjunto.</p>
 *
 * <p>Esta petición solo cubre los datos de la inspección: no permite cambiar el vehículo,
 * el cliente, los daños ni las fotografías de la recepción.</p>
 */
public record ActualizarRecepcionRequest(

        /** Kilometraje declarado al ingresar el vehículo. */
        @PositiveOrZero(message = "El kilometraje no puede ser negativo")
        @Max(value = 99_999_999, message = "El kilometraje no puede superar 99999999 km")
        Integer mileage,

        /** Nivel de combustible (Reserva, 1/4, 1/2, 3/4, Lleno, etc.). */
        @Size(max = 20, message = "El nivel de combustible no puede superar 20 caracteres")
        String fuelLevel,

        /** Descripción del estado exterior del vehículo. */
        @Size(max = 2000, message = "El estado exterior no puede superar 2000 caracteres")
        String exteriorState,

        /** Descripción del estado general del vehículo. */
        @Size(max = 2000, message = "El estado general no puede superar 2000 caracteres")
        String generalState,

        /** Accesorios entregados con el vehículo. */
        @Size(max = 50, message = "No se pueden registrar más de 50 accesorios")
        List<@Size(max = 100, message = "Cada accesorio no puede superar 100 caracteres") String> accessories,

        /** Síntomas reportados por el cliente. */
        @Size(max = 2000, message = "Los síntomas del cliente no pueden superar 2000 caracteres")
        String customerSymptoms,

        /** Observaciones internas de la recepción. */
        @Size(max = 2000, message = "Las observaciones no pueden superar 2000 caracteres")
        String observations
) {
}
