package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    private static Order sampleOrder(String transactionId, String ownerEmail) {
        Order order = new Order();
        order.setId(42);
        order.setTransactionId(transactionId);
        order.setUser(new User(ownerEmail, "hash", Role.USER, "Cliente Demo"));
        return order;
    }

    @Test
    void listAllOrdersDelegatesToEntityGraphQuery() {
        Order order = sampleOrder("tx-1", "cliente@test.com");
        when(orderRepository.findAllWithDetailsByOrderByOrderDateDesc()).thenReturn(List.of(order));

        List<Order> result = orderService.listAllOrders();

        assertThat(result).containsExactly(order);
        verify(orderRepository).findAllWithDetailsByOrderByOrderDateDesc();
    }

    @Test
    void getOrderForConfirmationAllowsOwnerCaseInsensitivelyAndAllowsAdmin() {
        Order order = sampleOrder("tx-owner-1", "cliente@test.com");
        when(orderRepository.findWithDetailsByTransactionId("tx-owner-1")).thenReturn(Optional.of(order));

        Order forOwner = orderService.getOrderForConfirmation("  tx-owner-1  ", "CLIENTE@test.com", false);
        Order forAdmin = orderService.getOrderForConfirmation("tx-owner-1", "admin@test.com", true);

        assertThat(forOwner).isSameAs(order);
        assertThat(forAdmin).isSameAs(order);
    }

    @Test
    void getOrderForConfirmationThrowsAccessDeniedForDifferentNonAdminUser() {
        Order order = sampleOrder("tx-owner-2", "cliente@test.com");
        when(orderRepository.findWithDetailsByTransactionId("tx-owner-2")).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.getOrderForConfirmation("tx-owner-2", "otro@test.com", false))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("No tiene permiso para ver esta orden");
    }

    @Test
    void getOrderForConfirmationReturnsNullWhenTransactionIdIsBlankOrNotFound() {
        assertThat(orderService.getOrderForConfirmation(null, "cliente@test.com", false)).isNull();
        assertThat(orderService.getOrderForConfirmation("   ", "cliente@test.com", false)).isNull();
        verifyNoInteractions(orderRepository);

        when(orderRepository.findWithDetailsByTransactionId("tx-missing")).thenReturn(Optional.empty());
        assertThat(orderService.getOrderForConfirmation("tx-missing", "cliente@test.com", false)).isNull();
    }

    @Test
    void deleteOrderThrowsResourceNotFoundWhenMissing() {
        when(orderRepository.existsById(99)).thenReturn(false);

        assertThatThrownBy(() -> orderService.deleteOrder(99))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Pedido no encontrado.");

        verify(orderRepository, never()).deleteById(99);
    }

    @Test
    void deleteOrderThrowsResourceInUseOnDataIntegrityViolation() {
        when(orderRepository.existsById(7)).thenReturn(true);
        doThrow(new DataIntegrityViolationException("FK constraint")).when(orderRepository).flush();

        assertThatThrownBy(() -> orderService.deleteOrder(7))
                .isInstanceOf(ResourceInUseException.class)
                .hasMessage("No se puede eliminar el pedido porque tiene registros asociados.");

        verify(orderRepository).deleteById(7);
        verify(orderRepository).flush();
    }

    @Test
    void deleteOrderDeletesAndFlushesWhenPresent() {
        when(orderRepository.existsById(12)).thenReturn(true);

        orderService.deleteOrder(12);

        InOrder inOrder = inOrder(orderRepository);
        inOrder.verify(orderRepository).existsById(12);
        inOrder.verify(orderRepository).deleteById(12);
        inOrder.verify(orderRepository).flush();
    }
}
