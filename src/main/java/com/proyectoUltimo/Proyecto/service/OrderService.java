package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.model.Order;

import java.util.List;

/**
 * Contract for administrative order listing, deletion, and owner-verified confirmation lookup.
 */
public interface OrderService {

    /**
     * Lists all orders with pre-fetched details ordered by descending order date.
     */
    List<Order> listAllOrders();

    /**
     * Loads an order with details for confirmation and enforces owner-or-admin access control.
     *
     * @param transactionId  order transaction identifier
     * @param requesterEmail authenticated user's email
     * @param isAdmin        whether the authenticated user holds {@code ADMIN} authority
     * @return matching {@link Order}, or {@code null} if {@code transactionId} is blank or not found
     * @throws org.springframework.security.access.AccessDeniedException if the requester is neither owner nor admin
     */
    Order getOrderForConfirmation(String transactionId, String requesterEmail, boolean isAdmin);

    /**
     * Deletes an order by ID after verifying existence and flushing referential constraints.
     */
    void deleteOrder(Integer id);
}
