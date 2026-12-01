package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.CartItemRequest;
import com.proyectoUltimo.Proyecto.model.Address;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderItem;
import com.proyectoUltimo.Proyecto.model.OrderStatus;
import com.proyectoUltimo.Proyecto.model.PaymentForm;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import tools.jackson.databind.ObjectMapper;
import com.proyectoUltimo.Proyecto.repository.AddressRepository;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock
    private ProductsRepository productsRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private AddressRepository addressRepository;

    private CheckoutServiceImpl checkoutService;

    @BeforeEach
    void setUp() {
        checkoutService = new CheckoutServiceImpl(productsRepository, orderRepository, addressRepository);
    }

    private static PaymentForm validForm() {
        PaymentForm form = new PaymentForm();
        form.setAddress("Calle 10 # 20-30");
        form.setCity("Neiva");
        form.setState("Huila");
        form.setCountry("Colombia");
        form.setPostalCode("410001");
        form.setPaymentMethod("SIMULADO_TARJETA");
        form.setSaveInfo(true);
        return form;
    }

    private static CartItemRequest cartItem(Integer id, Integer quantity) {
        CartItemRequest req = new CartItemRequest();
        req.setId(id);
        req.setCantidad(quantity);
        return req;
    }

    private static Product product(Integer id, String name, String price, Integer quantity) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setPrice(new BigDecimal(price));
        p.setQuantity(quantity);
        return p;
    }

    @Test
    void decrementsStockInAscendingProductIdOrderBeforePersistingAddressAndOrderWithBigDecimalPrecision() {
        User user = new User("cliente@test.com", "hash", Role.USER, "Cliente Demo");
        Product p2 = product(2, "Plato B", "19999.99", 10);
        Product p9 = product(9, "Plato A", "10000.01", 10);

        when(productsRepository.findById(2)).thenReturn(Optional.of(p2));
        when(productsRepository.findById(9)).thenReturn(Optional.of(p9));
        when(productsRepository.decrementStockIfAvailable(2, 3)).thenReturn(1);
        when(productsRepository.decrementStockIfAvailable(9, 1)).thenReturn(1);
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Intentionally send product 9 before product 2 to verify deterministic ascending lock order.
        Order saved = checkoutService.processCheckout(user, validForm(), List.of(cartItem(9, 1), cartItem(2, 3)));

        InOrder order = inOrder(productsRepository, addressRepository, orderRepository);
        order.verify(productsRepository).decrementStockIfAvailable(2, 3);
        order.verify(productsRepository).decrementStockIfAvailable(9, 1);
        order.verify(addressRepository).save(any(Address.class));
        order.verify(orderRepository).save(any(Order.class));

        // 3 * 19999.99 (59999.97) + 1 * 10000.01 (10000.01) + 5000.00 shipping = 74999.98
        assertEquals(new BigDecimal("74999.98"), saved.getTotalAmount());
        org.junit.jupiter.api.Assertions.assertNotNull(saved.getOrderDate());
    }

    @Test
    void concurrentStockDepletionAbortsBeforeSavingAddressOrOrder() {
        User user = new User("cliente@test.com", "hash", Role.USER, "Cliente Demo");
        Product p1 = product(1, "Mojarra", "25000.00", 5);
        Product p2 = product(2, "Pollo", "18000.00", 5);

        when(productsRepository.findById(1)).thenReturn(Optional.of(p1));
        when(productsRepository.findById(2)).thenReturn(Optional.of(p2));
        when(productsRepository.decrementStockIfAvailable(1, 2)).thenReturn(1);
        when(productsRepository.decrementStockIfAvailable(2, 2)).thenReturn(0);

        assertThrows(CheckoutValidationException.class,
                () -> checkoutService.processCheckout(user, validForm(), List.of(cartItem(1, 2), cartItem(2, 2))));

        verify(addressRepository, never()).save(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void transientProductsHaveNullIdAndRemainDistinctInHashSet() {
        Product first = new Product();
        first.setName("A");
        Product second = new Product();
        second.setName("B");

        assertNotEquals(first, second);
        Set<Product> set = new HashSet<>();
        set.add(first);
        set.add(second);
        assertEquals(2, set.size());

        Product persistedA = product(42, "A", "1000.00", 1);
        Product persistedB = product(42, "A copy", "1000.00", 2);
        assertEquals(persistedA, persistedB);
        assertEquals(persistedA.hashCode(), persistedB.hashCode());
    }

    @Test
    void orderAndOrderItemSerializeWithoutJsonRecursionOrUserLeak() {
        User owner = new User("json@test.local", "$2a$10$secret", Role.USER, "Json Owner");
        Address address = new Address();
        address.setUser(owner);
        address.setStreet("Calle 1");

        Order order = new Order();
        order.setId(10);
        order.setUser(owner);
        order.setShippingAddress(address);
        order.setStatus(OrderStatus.SIMULADO_PAGADO);
        order.setTransactionId("tx-json-10");

        OrderItem item = new OrderItem();
        item.setId(20);
        item.setOrder(order);
        item.setProduct(product(5, "Pollo", "30000.00", 2));
        item.setQuantity(1);
        item.setPrice(new BigDecimal("30000.00"));
        order.setOrderItems(List.of(item));

        String json = new ObjectMapper().writeValueAsString(order);
        org.junit.jupiter.api.Assertions.assertTrue(json.contains("\"tx-json-10\""));
        org.junit.jupiter.api.Assertions.assertFalse(json.contains("$2a$10$secret"));
        org.junit.jupiter.api.Assertions.assertFalse(json.contains("json@test.local"));
    }
}
