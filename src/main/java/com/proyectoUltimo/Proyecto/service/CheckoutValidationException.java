package com.proyectoUltimo.Proyecto.service;

/**
 * Domain exception thrown when checkout validation or stock reservation fails.
 * Triggers transaction rollback while carrying a user-safe validation message.
 */
public class CheckoutValidationException extends RuntimeException {

    public CheckoutValidationException(String message) {
        super(message);
    }
}
