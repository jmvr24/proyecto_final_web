package com.proyectoUltimo.Proyecto.exception;

/**
 * Signals a uniqueness conflict such as registering an already-existing email address.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
