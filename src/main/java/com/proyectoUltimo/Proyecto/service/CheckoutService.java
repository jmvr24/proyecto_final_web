package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.CartItemRequest;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.PaymentForm;
import com.proyectoUltimo.Proyecto.model.User;

import java.math.BigDecimal;
import java.util.List;

/**
 * Transactional checkout service contract.
 */
public interface CheckoutService {

    BigDecimal SHIPPING_COST = new BigDecimal("5000.00");

    Order processCheckout(User user, PaymentForm paymentForm, List<CartItemRequest> cartItems);
}
