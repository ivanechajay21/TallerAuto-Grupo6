package com.sigtm.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos del autoregistro público de una cuenta.
 *
 * <p>Solo se admiten los roles operativos (mecánico, almacenero y recepcionista);
 * el rol administrador y el de gerente nunca pueden solicitarse desde el formulario
 * público. La contraseña se valida además con {@code PasswordPolicy}.</p>
 *
 * @param name      nombres del usuario
 * @param lastName  apellidos del usuario
 * @param username  nombre de usuario único
 * @param email     correo electrónico único; recibe el enlace de verificación
 * @param phone     teléfono opcional
 * @param password  contraseña en texto plano
 * @param roleName  rol solicitado, entre los permitidos
 */
public record RegistroRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre no puede superar 100 caracteres")
        String name,

        @NotBlank(message = "El apellido es obligatorio")
        @Size(max = 100, message = "El apellido no puede superar 100 caracteres")
        String lastName,

        @NotBlank(message = "El usuario es obligatorio")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,30}$",
                message = "El usuario debe tener entre 3 y 30 caracteres (letras, números, punto, guion o guion bajo)")
        String username,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 150, message = "El correo no puede superar 150 caracteres")
        String email,

        @Size(max = 20, message = "El teléfono no puede superar 20 caracteres")
        String phone,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 12, max = 72, message = "La contraseña debe tener entre 12 y 72 caracteres")
        String password,

        @NotBlank(message = "Debes seleccionar un rol")
        String roleName
) {
}
