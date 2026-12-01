package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Default implementation of {@link OrderService} using {@code @EntityGraph} queries
 * and explicit ownership checks on confirmation views.
 */
@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private static final String ORDER_NOT_FOUND_MESSAGE = "Pedido no encontrado.";
    private static final String ORDER_IN_USE_MESSAGE =
            "No se puede eliminar el pedido porque tiene registros asociados.";
    private static final String ORDER_ACCESS_DENIED_MESSAGE = "No tiene permiso para ver esta orden";

    private final OrderRepository orderRepository;

    public OrderServiceImpl(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> listAllOrders() {
        return orderRepository.findAllWithDetailsByOrderByOrderDateDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public Order getOrderForConfirmation(String transactionId, String requesterEmail, boolean isAdmin) {
        if (transactionId == null || transactionId.isBlank()) {
            return null;
        }

        Order order = orderRepository.findWithDetailsByTransactionId(transactionId.trim()).orElse(null);
        if (order == null) {
            return null;
        }

        boolean isOwner = requesterEmail != null
                && order.getUser() != null
                && order.getUser().getEmail() != null
                && order.getUser().getEmail().equalsIgnoreCase(requesterEmail.trim());

        if (!isOwner && !isAdmin) {
            throw new AccessDeniedException(ORDER_ACCESS_DENIED_MESSAGE);
        }

        return order;
    }

    @Override
    @Transactional
    public void deleteOrder(Integer id) {
        if (id == null || !orderRepository.existsById(id)) {
            throw new ResourceNotFoundException(ORDER_NOT_FOUND_MESSAGE);
        }

        try {
            orderRepository.deleteById(id);
            orderRepository.flush();
        } catch (EmptyResultDataAccessException ex) {
            log.warn("Attempted to delete non-existent order id={}: {}", id, ex.getMessage());
            throw new ResourceNotFoundException(ORDER_NOT_FOUND_MESSAGE);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete order id={} due to existing references: {}", id, ex.getMessage());
            throw new ResourceInUseException(ORDER_IN_USE_MESSAGE, ex);
        }
    }
}
