package com.proyectoUltimo.Proyecto.repository;

import com.proyectoUltimo.Proyecto.model.Order;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Order} entities.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, Integer> {

    Order findByTransactionId(String transactionId);

    @EntityGraph(attributePaths = { "user", "shippingAddress", "orderItems", "orderItems.product" })
    List<Order> findAllWithDetailsByOrderByOrderDateDesc();

    @EntityGraph(attributePaths = { "user", "shippingAddress", "orderItems", "orderItems.product" })
    Optional<Order> findWithDetailsByTransactionId(String transactionId);
}
