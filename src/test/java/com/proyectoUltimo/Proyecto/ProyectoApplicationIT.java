package com.proyectoUltimo.Proyecto;

import com.proyectoUltimo.Proyecto.dto.CartItemRequest;
import com.proyectoUltimo.Proyecto.model.Address;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderStatus;
import com.proyectoUltimo.Proyecto.model.PaymentForm;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.AddressRepository;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.CheckoutService;
import com.proyectoUltimo.Proyecto.service.CheckoutValidationException;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProyectoApplicationIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CheckoutService checkoutService;

    @Autowired
    private ProductsRepository productsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AddressRepository addressRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void contextLoads() {
    }

    @Test
    void openApiAndSwaggerUiWorkForAdminAndRejectRegularUser() throws Exception {
        CustomUserDetail admin = new CustomUserDetail(new User("admin-openapi@test.local", "hash", Role.ADMIN, "Admin OpenAPI"));
        CustomUserDetail regular = new CustomUserDetail(new User("user-openapi@test.local", "hash", Role.USER, "User OpenAPI"));

        mockMvc.perform(get("/v3/api-docs").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"openapi\"")))
                .andExpect(content().string(containsString("/api/admin_user")))
                .andExpect(content().string(containsString("/api/products")));

        mockMvc.perform(get("/swagger-ui/index.html").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));

        mockMvc.perform(get("/v3/api-docs").with(user(regular)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/swagger-ui/index.html").with(user(regular)))
                .andExpect(status().isForbidden());
    }

    @Test
    void transactionalCheckoutRollsBackFirstProductDecrementWhenSecondFailsInDatabase() {
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        User user = userRepository.save(new User(
                "tx-rollback-" + uniqueSuffix + "@test.local",
                "$2a$10$dummyhashfortesting0000000000000000000000000000000000",
                Role.USER,
                "Tx Test User"));

        Product p1 = new Product();
        p1.setName("Tx Product 1 " + uniqueSuffix);
        p1.setBrand("Test");
        p1.setCategory("Test");
        p1.setPrice(new BigDecimal("15000.50"));
        p1.setDescription("Temporary test product for transactional rollback verification");
        p1.setCreatedAt(LocalDateTime.now());
        p1.setQuantity(5);
        p1 = productsRepository.save(p1);

        Product p2 = new Product();
        p2.setName("Tx Product 2 " + uniqueSuffix);
        p2.setBrand("Test");
        p2.setCategory("Test");
        p2.setPrice(new BigDecimal("20000.25"));
        p2.setDescription("Temporary test product for transactional rollback verification");
        p2.setCreatedAt(LocalDateTime.now());
        p2.setQuantity(1);
        p2 = productsRepository.save(p2);

        long initialOrders = orderRepository.count();
        long initialAddresses = addressRepository.count();

        try {
            PaymentForm form = new PaymentForm();
            form.setAddress("Calle Rollback 123");
            form.setCity("Neiva");
            form.setState("Huila");
            form.setCountry("Colombia");
            form.setPostalCode("410001");
            // Invalid payment method triggers CheckoutValidationException AFTER SQL decrementStockIfAvailable
            // and addressRepository.save() execute inside @Transactional, proving real PostgreSQL rollback.
            form.setPaymentMethod("METODO_INVALIDO_ROLLBACK");

            CartItemRequest item1 = new CartItemRequest();
            item1.setId(p1.getId());
            item1.setCantidad(2);
            CartItemRequest item2 = new CartItemRequest();
            item2.setId(p2.getId());
            item2.setCantidad(1);

            User finalUser = user;
            assertThrows(CheckoutValidationException.class,
                    () -> checkoutService.processCheckout(finalUser, form, List.of(item1, item2)));

            Product reloadedP1 = productsRepository.findById(p1.getId()).orElseThrow();
            Product reloadedP2 = productsRepository.findById(p2.getId()).orElseThrow();
            assertEquals(5, reloadedP1.getQuantity(), "First product stock must roll back to 5 in PostgreSQL");
            assertEquals(1, reloadedP2.getQuantity(), "Second product stock must roll back to 1 in PostgreSQL");
            assertEquals(initialOrders, orderRepository.count(), "No order may be persisted on rollback");
            assertEquals(initialAddresses, addressRepository.count(), "No address may be persisted on rollback");
        } finally {
            productsRepository.deleteById(p2.getId());
            productsRepository.deleteById(p1.getId());
            userRepository.deleteById(user.getId());
        }
    }

    @Test
    void multipleOrdersCanShareOneShippingAddressAndDeletingOrderKeepsAddress() {
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        User user = userRepository.save(new User(
                "addr-reuse-" + uniqueSuffix + "@test.local",
                "$2a$10$dummyhashfortesting0000000000000000000000000000000000",
                Role.USER,
                "Address Test User"));

        Address sharedAddress = new Address();
        sharedAddress.setUser(user);
        sharedAddress.setStreet("Carrera 5 # 10-15");
        sharedAddress.setCity("Neiva");
        sharedAddress.setState("Huila");
        sharedAddress.setCountry("Colombia");
        sharedAddress.setPostalCode("410001");
        sharedAddress.setIsDefault(true);
        sharedAddress = addressRepository.save(sharedAddress);

        Order firstOrder = null;
        Order secondOrder = null;
        try {
            firstOrder = new Order();
            firstOrder.setUser(user);
            firstOrder.setOrderDate(LocalDateTime.now());
            firstOrder.setTotalAmount(new BigDecimal("30000.00"));
            firstOrder.setStatus(OrderStatus.SIMULADO_PAGADO);
            firstOrder.setPaymentMethod("Simulación Sandbox (Tarjeta)");
            firstOrder.setTransactionId("tx-addr-1-" + uniqueSuffix);
            firstOrder.setShippingAddress(sharedAddress);
            firstOrder = orderRepository.save(firstOrder);

            secondOrder = new Order();
            secondOrder.setUser(user);
            secondOrder.setOrderDate(LocalDateTime.now());
            secondOrder.setTotalAmount(new BigDecimal("45000.00"));
            secondOrder.setStatus(OrderStatus.SIMULADO_PAGADO);
            secondOrder.setPaymentMethod("Simulación Sandbox (Tarjeta)");
            secondOrder.setTransactionId("tx-addr-2-" + uniqueSuffix);
            secondOrder.setShippingAddress(sharedAddress);
            secondOrder = orderRepository.save(secondOrder);

            orderRepository.deleteById(firstOrder.getId());
            orderRepository.flush();
            firstOrder = null;

            assertTrue(addressRepository.findById(sharedAddress.getId()).isPresent(),
                    "Deleting an order must NOT cascade-delete a shared shipping address");
        } finally {
            if (firstOrder != null && firstOrder.getId() != null) {
                orderRepository.deleteById(firstOrder.getId());
            }
            if (secondOrder != null && secondOrder.getId() != null) {
                orderRepository.deleteById(secondOrder.getId());
            }
            addressRepository.deleteById(sharedAddress.getId());
            userRepository.deleteById(user.getId());
        }
    }
}
