package com.sigtm.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Datos editables de una cita.
 *
 * <p>Es un DTO deliberadamente cerrado: el cliente y el vehículo se resuelven
 * desde la ruta y el estado lo controla el servicio, de modo que una petición no
 * puede inyectar un {@code id}, reasignar la cita ni forzar su estado.</p>
 *
 * @param appointmentDate        fecha de la cita
 * @param appointmentTime        hora de la cita
 * @param requestedService       servicio solicitado
 * @param priority               prioridad (NORMAL, ALTA o URGENTE)
 * @param estimatedDurationMinutes duración estimada en minutos
 * @param observations            observaciones opcionales
 * @param mechanicId              mecánico que atenderá la cita; puede ser {@code null}.
 *                                Al crear una cita, {@code null} o {@code 0} la dejan sin
 *                                mecánico. Al editarla, {@code null} conserva el mecánico
 *                                actual y {@code 0} lo quita.
 */
public record CitaRequest(
        @NotNull(message = "La fecha es obligatoria")
        LocalDate appointmentDate,

        @NotNull(message = "La hora es obligatoria")
        LocalTime appointmentTime,

        @NotBlank(message = "El servicio es obligatorio")
        @Size(max = 150, message = "El servicio no puede superar 150 caracteres")
        String requestedService,

        @Size(max = 20, message = "La prioridad no puede superar 20 caracteres")
        String priority,

        @Min(value = 1, message = "La duración debe ser mayor a cero")
        @Max(value = 1440, message = "La duración no puede superar 24 horas")
        Integer estimatedDurationMinutes,

        @Size(max = 2000, message = "Las observaciones no pueden superar 2000 caracteres")
        String observations,

        Long mechanicId
) {
}
