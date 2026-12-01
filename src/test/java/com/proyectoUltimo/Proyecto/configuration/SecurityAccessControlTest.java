package com.proyectoUltimo.Proyecto.configuration;

import com.proyectoUltimo.Proyecto.controller.*;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.CustomSuccesHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.ImageService;
import com.proyectoUltimo.Proyecto.service.UsReportService;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        AdminPedidos.class,
        ClienteController.class,
        ProductsController.class,
        InventoryController.class,
        ClientApiContrller.class,
        ProductsApiController.class,
        PublicProductsController.class,
        UserController.class
})
@Import({
        SecurityConfig.class,
        CustomSuccesHandler.class,
        SecurityAccessControlTest.StubConfig.class
})
class SecurityAccessControlTest {

    @TestConfiguration
    static class StubConfig {
        @Bean
        DataSource dataSource() {
            return new AbstractDataSource() {
                @Override
                public Connection getConnection() {
                    throw new UnsupportedOperationException("Not needed for security slice tests");
                }

                @Override
                public Connection getConnection(String username, String password) {
                    throw new UnsupportedOperationException("Not needed for security slice tests");
                }
            };
        }

        @Bean
        UsReportService usReportService(UserRepository userRepository) {
            return new UsReportService(userRepository);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ProductsRepository productsRepository;

    @MockitoBean
    private ImageService imageService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserPdfReportService userPdfReportService;

    private static CustomUserDetail regularUser() {
        return new CustomUserDetail(new User("cliente@test.com", "hash", Role.USER, "Cliente Demo"));
    }

    private static CustomUserDetail adminUser() {
        return new CustomUserDetail(new User("admin@test.com", "hash", Role.ADMIN, "Admin Demo"));
    }

    @Test
    void anonymousCanAccessPublicMenuStaticJsAndPublicProductApi() throws Exception {
        when(productsRepository.findAll(any(Sort.class))).thenReturn(List.of());

        mockMvc.perform(get("/producto"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy", "frame-ancestors 'none'"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));

        mockMvc.perform(get("/js/carrito.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk());
    }

    @Test
    void regularUserIsForbiddenFromAllAdminRoutesAndSwagger() throws Exception {
        CustomUserDetail regular = regularUser();

        mockMvc.perform(get("/admin").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin_pedidos").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin_user").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/create").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin_producto").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin_user").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/products/1").with(user(regular)).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(get("/swagger-ui/index.html").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/v3/api-docs").with(user(regular))).andExpect(status().isForbidden());
        mockMvc.perform(get("/v3/api-docs.yaml").with(user(regular))).andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAdminViewsAndFormsIncludeCsrfToken() throws Exception {
        CustomUserDetail admin = adminUser();
        when(userDetailsService.loadUserByUsername("admin@test.com")).thenReturn(admin);
        when(orderRepository.findAll()).thenReturn(List.of());
        when(userRepository.findAll(any(Sort.class))).thenReturn(List.of());
        when(productsRepository.findAll(any(Sort.class))).thenReturn(List.of());

        mockMvc.perform(get("/admin").with(user(admin))).andExpect(status().isOk());
        mockMvc.perform(get("/admin_pedidos").with(user(admin))).andExpect(status().isOk());
        mockMvc.perform(get("/admin_user").with(user(admin))).andExpect(status().isOk());
        mockMvc.perform(get("/admin_producto").with(user(admin))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin_user").with(user(admin))).andExpect(status().isOk());

        mockMvc.perform(get("/create").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(get("/admin_producto/CreateProduct").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void postMutationsWithoutCsrfAreRejectedWith403() throws Exception {
        CustomUserDetail admin = adminUser();

        mockMvc.perform(post("/admin_pedidos/eliminar/1").with(user(admin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin_user/eliminar/1").with(user(admin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin_producto/ProductDelete").param("id", "1").with(user(admin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/logout").with(user(admin)))
                .andExpect(status().isForbidden());

        verify(orderRepository, never()).deleteById(any());
        verify(userRepository, never()).deleteById(any());
    }

    @Test
    void getDestructiveRoutesAndGetLogoutAreRejectedWhilePostWithCsrfSucceeds() throws Exception {
        CustomUserDetail admin = adminUser();

        mockMvc.perform(get("/admin_pedidos/eliminar/1").with(user(admin)))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/admin_user/eliminar/2").with(user(admin)))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/admin_producto/ProductDelete").param("id", "3").with(user(admin)))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/logout").with(user(admin)))
                .andExpect(status().isNotFound());

        verify(orderRepository, never()).deleteById(any());
        verify(userRepository, never()).deleteById(any());

        when(productsRepository.findById(3)).thenReturn(Optional.empty());

        mockMvc.perform(post("/admin_pedidos/eliminar/1").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_pedidos"));
        verify(orderRepository).deleteById(1);

        mockMvc.perform(post("/admin_user/eliminar/2").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_user"));
        verify(userRepository).deleteById(2);

        mockMvc.perform(post("/admin_producto/ProductDelete").param("id", "3").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"));

        mockMvc.perform(post("/logout").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/?logout=true"))
                .andExpect(cookie().maxAge("JSESSIONID", 0));
    }

    @Test
    void adminCreateEncodesPasswordAndRejectsDuplicateEmailWithoutLeadingSlashView() throws Exception {
        CustomUserDetail admin = adminUser();
        when(userRepository.findByEmailIgnoreCase("duplicado@test.com"))
                .thenReturn(new User("duplicado@test.com", "hash", Role.USER, "Existente"));

        mockMvc.perform(post("/create")
                        .with(user(admin))
                        .with(csrf())
                        .param("email", "duplicado@test.com")
                        .param("fullname", "Usuario Duplicado")
                        .param("role", "USER")
                        .param("password", "Password123!"))
                .andExpect(status().isOk())
                .andExpect(view().name("create"))
                .andExpect(model().attributeHasFieldErrors("clientDto", "email"));

        when(userRepository.findByEmailIgnoreCase("nuevo@test.com")).thenReturn(null);

        mockMvc.perform(post("/create")
                        .with(user(admin))
                        .with(csrf())
                        .param("email", "Nuevo@Test.com")
                        .param("fullname", "Nuevo Usuario")
                        .param("role", "USER")
                        .param("password", "Password123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_user"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("nuevo@test.com", saved.getEmail());
        assertNotNull(saved.getPassword());
        assertNotEquals("Password123!", saved.getPassword());
        assertTrue(saved.getPassword().startsWith("$2"));
    }

    @Test
    void adminDeleteUserHandlesDataIntegrityViolationWithFlashError() throws Exception {
        CustomUserDetail admin = adminUser();
        doThrow(new DataIntegrityViolationException("FK constraint"))
                .when(userRepository).deleteById(77);

        mockMvc.perform(post("/admin_user/eliminar/77").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_user"))
                .andExpect(flash().attributeExists("error"));
    }
}
