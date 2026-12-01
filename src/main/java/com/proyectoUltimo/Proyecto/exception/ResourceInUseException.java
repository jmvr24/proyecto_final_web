package com.proyectoUltimo.Proyecto.exception;

/**
 * Signals that a resource cannot be removed because dependent records still reference it.
 */
public class ResourceInUseException extends RuntimeException {

    public ResourceInUseException(String message) {
        super(message);
    }

    public ResourceInUseException(String message, Throwable cause) {
        super(message, cause);
    }
}
