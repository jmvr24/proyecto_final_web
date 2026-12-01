package com.proyectoUltimo.Proyecto.model;

/**
 * Lifecycle statuses for customer orders persisted as strings in {@code orders.status}.
 * Includes legacy values ({@code PENDIENTE}, {@code PAGADO}) for backward compatibility.
 */
public enum OrderStatus {
    PENDIENTE,
    PENDIENTE_ENTREGA,
    SIMULADO_PAGADO,
    PAGADO,
    CANCELADO
}
