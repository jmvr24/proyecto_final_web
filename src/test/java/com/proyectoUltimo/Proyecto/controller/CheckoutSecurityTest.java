package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.configuration.SecurityConfig;
import com.proyectoUltimo.Proyecto.model.Address;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderItem;
import com.proyectoUltimo.Proyecto.model.OrderStatus;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.AddressRepository;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.service.CheckoutServiceImpl;
import com.proyectoUltimo.Proyecto.service.CustomSuccessHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.OrderServiceImpl;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(ProductsPagoController.class)
@Import({
        SecurityConfig.class,
        CustomSuccessHandler.class,
        CheckoutServiceImpl.class,
        OrderServiceImpl.class
})
class CheckoutSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private ProductsRepository productsRepository;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private AddressRepository addressRepository;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static User ownerUser() {
        return new User("cliente@test.com", "hash", Role.USER, "Cliente Demo");
    }

    private static User otherUser() {
        return new User("otro@test.com", "hash", Role.USER, "Otro Cliente");
    }

    private static User adminUser() {
        return new User("admin@test.com", "hash", Role.ADMIN, "Admin Demo");
    }

    private static Product sampleProduct(Integer id, String name, String price, int quantity) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setQuantity(quantity);
        return product;
    }

    private static Order sampleOrder(String transactionId, User owner) {
        Address address = new Address();
        address.setUser(owner);
        address.setStreet("Calle 10 # 20-30");
        address.setCity("Neiva");
        address.setState("Huila");
        address.setCountry("Colombia");
        address.setPostalCode("410001");

        Product product = sampleProduct(1, "Mojarra Frita", "25000.00", 5);

        Order order = new Order();
        order.setId(42);
        order.setUser(owner);
        order.setTransactionId(transactionId);
        order.setShippingAddress(address);
        order.setTotalAmount(new BigDecimal("55000.00"));
        order.setStatus(OrderStatus.SIMULADO_PAGADO);
        order.setPaymentMethod("Simulación Sandbox (Tarjeta)");

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(2);
        item.setPrice(new BigDecimal("25000.00"));
        order.setOrderItems(List.of(item));

        return order;
    }

    @Test
    void paymentPageExcludesRawCardFieldsAndIncludesCsrfAndSandboxMethods() throws Exception {
        User owner = ownerUser();
        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);

        mockMvc.perform(get("/pago").with(user(new CustomUserDetail(owner))))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("user", "paymentForm"))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("SIMULADO_TARJETA")))
                .andExpect(content().string(not(containsString("cardNumber"))))
                .andExpect(content().string(not(containsString("expiryDate"))))
                .andExpect(content().string(not(containsString("cvv"))));
    }

    @Test
    void checkoutRejectsNegativeAndZeroQuantitiesWithoutPersisting() throws Exception {
        User owner = ownerUser();
        CustomUserDetail principal = new CustomUserDetail(owner);
        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);

        mockMvc.perform(post("/pago")
                        .with(user(principal))
                        .with(csrf())
                        .param("paymentMethod", "SIMULADO_TARJETA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", "[{\"id\":1,\"cantidad\":-10}]"))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("error", "user"));

        mockMvc.perform(post("/pago")
                        .with(user(principal))
                        .with(csrf())
                        .param("paymentMethod", "SIMULADO_TARJETA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", "[{\"id\":1,\"cantidad\":0}]"))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("error", "user"));

        verify(orderRepository, never()).save(any());
        verify(productsRepository, never()).decrementStockIfAvailable(any(), anyInt());
        verify(addressRepository, never()).save(any());
    }

    @Test
    void checkoutRejectsInsufficientStockAfterConsolidatingDuplicateProductIds() throws Exception {
        User owner = ownerUser();
        Product productOne = sampleProduct(1, "Mojarra Frita", "25000.00", 3);
        Product productTwo = sampleProduct(2, "Limonada Natural", "8000.00", 10);

        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);
        when(productsRepository.findById(1)).thenReturn(Optional.of(productOne));
        when(productsRepository.findById(2)).thenReturn(Optional.of(productTwo));

        // Product 1 appears twice (2 + 2 = 4) exceeding available stock of 3.
        String cartJson = "[{\"id\":2,\"cantidad\":1},{\"id\":1,\"cantidad\":2},{\"id\":1,\"cantidad\":2}]";

        mockMvc.perform(post("/pago")
                        .with(user(new CustomUserDetail(owner)))
                        .with(csrf())
                        .param("paymentMethod", "SIMULADO_TARJETA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", cartJson))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("error", "user"));

        verify(addressRepository, never()).save(any());
        verify(productsRepository, never()).decrementStockIfAvailable(any(), anyInt());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutRejectsEmptyAndMalformedCartWithoutPersisting() throws Exception {
        User owner = ownerUser();
        CustomUserDetail principal = new CustomUserDetail(owner);
        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);

        mockMvc.perform(post("/pago")
                        .with(user(principal))
                        .with(csrf())
                        .param("paymentMethod", "SIMULADO_TARJETA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", "[]"))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("error", "user"));

        mockMvc.perform(post("/pago")
                        .with(user(principal))
                        .with(csrf())
                        .param("paymentMethod", "SIMULADO_TARJETA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", "{invalid-json"))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("error", "user"));

        verify(addressRepository, never()).save(any());
        verify(productsRepository, never()).decrementStockIfAvailable(any(), anyInt());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutRejectsBlankShippingFieldsAndDisallowedPaymentMethod() throws Exception {
        User owner = ownerUser();
        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);

        mockMvc.perform(post("/pago")
                        .with(user(new CustomUserDetail(owner)))
                        .with(csrf())
                        .param("paymentMethod", "TARJETA_REAL")
                        .param("address", "   ")
                        .param("city", "")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "12")
                        .param("carritoData", "[{\"id\":1,\"cantidad\":1}]"))
                .andExpect(status().isOk())
                .andExpect(view().name("pago"))
                .andExpect(model().attributeExists("user"))
                .andExpect(model().attributeHasFieldErrors(
                        "paymentForm", "paymentMethod", "address", "city", "postalCode"));

        verify(addressRepository, never()).save(any());
        verify(productsRepository, never()).decrementStockIfAvailable(any(), anyInt());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void validSandboxCheckoutIgnoresTamperedClientPriceDeductsStockAddsCanonicalShippingAndRedirects() throws Exception {
        User owner = ownerUser();
        Product product = sampleProduct(1, "Mojarra Frita", "32000.00", 5);

        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);
        when(productsRepository.findById(1)).thenReturn(Optional.of(product));
        when(productsRepository.decrementStockIfAvailable(1, 2)).thenReturn(1);
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Client attempts to tamper price down to 0.01; server must resolve BigDecimal price + single $5000 shipping.
        String tamperedCartJson = "[{\"id\":1,\"cantidad\":2,\"precio\":0.01,\"nombre\":\"Tampered\"}]";

        MvcResult result = mockMvc.perform(post("/pago")
                        .with(user(new CustomUserDetail(owner)))
                        .with(csrf())
                        .param("paymentMethod", "SIMULADO_TARJETA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", tamperedCartJson))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        verify(productsRepository).decrementStockIfAvailable(1, 2);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();

        assertEquals(0, new BigDecimal("69000.00").compareTo(savedOrder.getTotalAmount()));
        assertEquals(OrderStatus.SIMULADO_PAGADO, savedOrder.getStatus());
        assertEquals("Simulación Sandbox (Tarjeta)", savedOrder.getPaymentMethod());
        assertEquals(1, savedOrder.getOrderItems().size());
        assertEquals(2, savedOrder.getOrderItems().get(0).getQuantity());
        assertEquals(0, new BigDecimal("32000.00").compareTo(savedOrder.getOrderItems().get(0).getPrice()));
        assertNotNull(savedOrder.getTransactionId());
        assertEquals("/confirmacion?transactionId=" + savedOrder.getTransactionId(),
                result.getResponse().getRedirectedUrl());
    }

    @Test
    void cashOnDeliveryCheckoutSetsPendingDeliveryStatus() throws Exception {
        User owner = ownerUser();
        Product product = sampleProduct(1, "Mojarra Frita", "20000.00", 4);

        when(userService.findByEmail("cliente@test.com")).thenReturn(owner);
        when(productsRepository.findById(1)).thenReturn(Optional.of(product));
        when(productsRepository.decrementStockIfAvailable(1, 1)).thenReturn(1);
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/pago")
                        .with(user(new CustomUserDetail(owner)))
                        .with(csrf())
                        .param("paymentMethod", "CONTRA_ENTREGA")
                        .param("address", "Calle 10 # 20-30")
                        .param("city", "Neiva")
                        .param("state", "Huila")
                        .param("country", "Colombia")
                        .param("postalCode", "410001")
                        .param("carritoData", "[{\"id\":1,\"cantidad\":1}]"))
                .andExpect(status().is3xxRedirection());

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertEquals(OrderStatus.PENDIENTE_ENTREGA, orderCaptor.getValue().getStatus());
        assertEquals("Contra entrega", orderCaptor.getValue().getPaymentMethod());
        assertEquals(0, new BigDecimal("25000.00").compareTo(orderCaptor.getValue().getTotalAmount()));
    }

    @Test
    void confirmationBlocksDifferentUserWith403AndExposesSubtotalAndShippingToOwnerAndAdmin() throws Exception {
        User owner = ownerUser();
        User other = otherUser();
        User admin = adminUser();
        Order order = sampleOrder("tx-owner-123", owner);

        when(orderRepository.findWithDetailsByTransactionId("tx-owner-123")).thenReturn(Optional.of(order));

        mockMvc.perform(get("/confirmacion")
                        .param("transactionId", "tx-owner-123")
                        .with(user(new CustomUserDetail(other))))
                .andExpect(status().isForbidden());

        User upperCaseOwner = new User("CLIENTE@test.com", "hash", Role.USER, "Cliente Demo");
        mockMvc.perform(get("/confirmacion")
                        .param("transactionId", "tx-owner-123")
                        .with(user(new CustomUserDetail(upperCaseOwner))))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmacion"))
                .andExpect(model().attributeExists("order", "subtotal", "shippingCost"))
                .andExpect(model().attribute("subtotal", new BigDecimal("50000.00")))
                .andExpect(model().attribute("shippingCost", new BigDecimal("5000.00")));

        mockMvc.perform(get("/confirmacion")
                        .param("transactionId", "tx-owner-123")
                        .with(user(new CustomUserDetail(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmacion"))
                .andExpect(model().attributeExists("order", "subtotal", "shippingCost"));
    }

    @Test
    void confirmationRedirectsWithoutLeakingErrorsWhenOrderIsMissing() throws Exception {
        User owner = ownerUser();
        when(orderRepository.findWithDetailsByTransactionId("tx-missing")).thenReturn(Optional.empty());

        mockMvc.perform(get("/confirmacion")
                        .param("transactionId", "tx-missing")
                        .with(user(new CustomUserDetail(owner))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/producto?error=orden_no_encontrada"));
    }
}
