package com.sigtm.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos de contacto para solicitar una demostración comercial desde el login.
 *
 * @param nombre   nombre del dueño o encargado del taller
 * @param taller   nombre comercial del taller
 * @param whatsapp número de WhatsApp de contacto
 * @param email    correo electrónico de contacto
 * @param plan     plan de interés (opcional)
 * @param mensaje  comentario adicional (opcional)
 */
public record CrearSolicitudDemoRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String nombre,

        @NotBlank(message = "El nombre del taller es obligatorio")
        @Size(max = 150, message = "El taller no puede superar 150 caracteres")
        String taller,

        @NotBlank(message = "El WhatsApp es obligatorio")
        @Size(max = 30, message = "El WhatsApp no puede superar 30 caracteres")
        String whatsapp,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 150, message = "El correo no puede superar 150 caracteres")
        String email,

        @Size(max = 60, message = "El plan no puede superar 60 caracteres")
        String plan,

        @Size(max = 500, message = "El mensaje no puede superar 500 caracteres")
        String mensaje) {
}
