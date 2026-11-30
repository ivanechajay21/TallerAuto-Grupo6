package com.sigtm.backend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción para operaciones rechazadas por el estado actual del recurso.
 *
 * <p>A diferencia de una validación de entrada ({@code 400}), este conflicto
 * indica que la operación es válida pero el recurso ya no admite cambios, por
 * ejemplo un plan de compra ya convertido en solicitud. Se traduce a
 * {@code 409 Conflict}.</p>
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class BusinessConflictException extends RuntimeException {
    public BusinessConflictException(String message) {
        super(message);
    }
}
