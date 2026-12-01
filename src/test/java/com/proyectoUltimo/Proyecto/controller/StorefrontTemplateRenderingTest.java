package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.configuration.SecurityConfig;
import com.proyectoUltimo.Proyecto.model.Address;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderItem;
import com.proyectoUltimo.Proyecto.model.OrderStatus;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.CheckoutService;
import com.proyectoUltimo.Proyecto.service.CustomSuccesHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        HomeController.class,
        PublicProductsController.class,
        UserController.class,
        AdminPedidos.class,
        ProductsPagoController.class
})
@Import({ SecurityConfig.class, CustomSuccesHandler.class })
class StorefrontTemplateRenderingTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductsRepository productsRepository;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private CheckoutService checkoutService;

    @Test
    void anonymousPublicViewsRenderCleanlyWithFixedCopyAndValidAccordionHtml() throws Exception {
        Product pollosInStock = new Product();
        pollosInStock.setId(10);
        pollosInStock.setName("Pollo Campestre");
        pollosInStock.setCategory("Pollos");
        pollosInStock.setPrice(new BigDecimal("38000.00"));
        pollosInStock.setDescription("Pollo asado al carbón");
        pollosInStock.setImageFileName("/images/pollo.jpg");
        pollosInStock.setQuantity(4);

        Product outOfStock = new Product();
        outOfStock.setId(11);
        outOfStock.setName("Cazuela Especial");
        outOfStock.setCategory("Cazuelas");
        outOfStock.setPrice(new BigDecimal("45000.00"));
        outOfStock.setDescription("Cazuela de mariscos");
        outOfStock.setImageFileName("/uploads/cazuela.png");
        outOfStock.setQuantity(0);

        when(productsRepository.findAll(any(Sort.class))).thenReturn(List.of(pollosInStock, outOfStock));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ver precios en el menú")))
                .andExpect(content().string(not(containsString("$$$$$"))))
                .andExpect(content().string(containsString("KM 4 en Vía Rivera Bajo Pedregal")))
                .andExpect(content().string(containsString("Síguenos en Redes")));

        mockMvc.perform(get("/producto"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Echa un vistazo")))
                .andExpect(content().string(containsString("Debe de iniciar sesión para poder realizar un")))
                .andExpect(content().string(containsString("<h2 class=\"accordion-header\">")))
                .andExpect(content().string(containsString("data-image=\"/images/pollo.jpg\"")))
                .andExpect(content().string(not(containsString("/images//images/"))))
                .andExpect(content().string(containsString("Agotado")))
                .andExpect(content().string(containsString("id=\"envio-carrito\">$0.00</span>")));

        mockMvc.perform(get("/sobreNosotros"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("KM 4 en Vía Rivera Bajo Pedregal")));

        mockMvc.perform(get("/ubicacion"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("KM 4 en Vía Rivera Bajo")));
    }

    @Test
    void authenticatedNavbarRendersCustomUserFullnameAndHandlesGenericSpringUserSafely() throws Exception {
        User domainUser = new User("maria@test.com", "hash", Role.USER, "María Gómez");

        mockMvc.perform(get("/").with(user(new CustomUserDetail(domainUser))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("María Gómez")))
                .andExpect(content().string(containsString("Mi Cuenta")))
                .andExpect(content().string(not(containsString("Panel Admin"))));

        // Non-CustomUserDetail principal (e.g. generic Spring Security User) must fall back to username without SpEL error.
        org.springframework.security.core.userdetails.User genericPrincipal =
                new org.springframework.security.core.userdetails.User(
                        "generic@test.com", "hash", List.of(new SimpleGrantedAuthority("USER")));

        mockMvc.perform(get("/sobreNosotros").with(user(genericPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("generic@test.com")));
    }

    @Test
    void adminOrdersAndConfirmationRenderDynamicStatusFlashAlertsAndExactSingleShipping() throws Exception {
        User admin = new User("admin@test.com", "hash", Role.ADMIN, "Admin Principal");
        User buyer = new User("cliente@test.com", "hash", Role.USER, "Juan Cliente");

        Product dish = new Product();
        dish.setId(5);
        dish.setName("Mojarra Dorada");
        dish.setPrice(new BigDecimal("25000.00"));
        dish.setQuantity(10);

        Address address = new Address();
        address.setUser(buyer);
        address.setStreet("Calle 12 # 4-50");
        address.setCity("Rivera");
        address.setState("Huila");
        address.setCountry("Colombia");
        address.setPostalCode("411020");

        Order order = new Order();
        order.setId(77);
        order.setUser(buyer);
        order.setOrderDate(LocalDateTime.of(2026, 11, 30, 14, 35));
        order.setShippingAddress(address);
        order.setStatus(OrderStatus.PENDIENTE_ENTREGA);
        order.setPaymentMethod("Contra entrega");
        order.setTransactionId("tx-render-77");
        order.setTotalAmount(new BigDecimal("55000.00"));

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(dish);
        item.setQuantity(2);
        item.setPrice(new BigDecimal("25000.00"));
        order.setOrderItems(List.of(item));

        when(orderRepository.findAll()).thenReturn(List.of(order));
        when(orderRepository.findByTransactionId("tx-render-77")).thenReturn(order);

        mockMvc.perform(get("/admin_pedidos")
                        .with(user(new CustomUserDetail(admin)))
                        .flashAttr("error", "Alerta de prueba"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Logo Restaurante Avenida")))
                .andExpect(content().string(not(containsString("Logo de Nancy"))))
                .andExpect(content().string(containsString("PENDIENTE_ENTREGA")))
                .andExpect(content().string(containsString("30/11/2026 14:35")))
                .andExpect(content().string(containsString("Alerta de prueba")));

        mockMvc.perform(get("/confirmacion")
                        .param("transactionId", "tx-render-77")
                        .with(user(new CustomUserDetail(buyer))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/js/limpiarCarro.js")))
                .andExpect(content().string(containsString("$50000.00")))
                .andExpect(content().string(containsString("$5000.00")))
                .andExpect(content().string(containsString("$55000.00")))
                .andExpect(content().string(not(containsString("$60000.00"))));
    }
}
