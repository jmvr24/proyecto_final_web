package com.proyectoUltimo.Proyecto.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Signals that a requested domain entity does not exist.
 * Annotated with {@link ResponseStatus} so both MVC and REST flows resolve to HTTP 404 when unhandled.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
