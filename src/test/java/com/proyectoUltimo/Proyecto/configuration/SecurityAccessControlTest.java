package com.proyectoUltimo.Proyecto.configuration;

import com.proyectoUltimo.Proyecto.controller.AdminPedidosController;
import com.proyectoUltimo.Proyecto.controller.ClientApiController;
import com.proyectoUltimo.Proyecto.controller.ClienteController;
import com.proyectoUltimo.Proyecto.controller.InventoryController;
import com.proyectoUltimo.Proyecto.controller.ProductsApiController;
import com.proyectoUltimo.Proyecto.controller.ProductsController;
import com.proyectoUltimo.Proyecto.controller.PublicProductsController;
import com.proyectoUltimo.Proyecto.controller.UserController;
import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.exception.DuplicateResourceException;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.service.CustomSuccessHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.OrderService;
import com.proyectoUltimo.Proyecto.service.ProductService;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = {
        AdminPedidosController.class,
        ClienteController.class,
        ProductsController.class,
        InventoryController.class,
        ClientApiController.class,
        ProductsApiController.class,
        PublicProductsController.class,
        UserController.class
})
@Import({
        SecurityConfig.class,
        CustomSuccessHandler.class,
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
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserPdfReportService userPdfReportService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static CustomUserDetail regularUser() {
        return new CustomUserDetail(new User("cliente@test.com", "hash", Role.USER, "Cliente Demo"));
    }

    private static CustomUserDetail adminUser() {
        return new CustomUserDetail(new User("admin@test.com", "hash", Role.ADMIN, "Admin Demo"));
    }

    @Test
    void anonymousCanAccessPublicMenuStaticJsAndPublicProductApi() throws Exception {
        when(productService.findAllDescendingById()).thenReturn(List.of());
        when(productService.findAllResponsesDescendingById()).thenReturn(List.of());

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
        UserResponseDto sampleUser = new UserResponseDto(7, "laura@test.com", "Laura Gómez", "USER");
        when(orderService.listAllOrders()).thenReturn(List.of());
        when(userService.listAllUsers()).thenReturn(List.of(sampleUser));
        when(userService.getUserById(7)).thenReturn(sampleUser);
        when(productService.findAllAscendingById()).thenReturn(List.of());

        mockMvc.perform(get("/admin").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Admin Demo")));
        mockMvc.perform(get("/admin_pedidos").with(user(admin))).andExpect(status().isOk());
        mockMvc.perform(get("/admin_user").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Laura Gómez")))
                .andExpect(content().string(containsString("laura@test.com")));
        mockMvc.perform(get("/admin_user/perfil/7").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Laura Gómez")))
                .andExpect(content().string(containsString("laura@test.com")));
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

        verify(orderService, never()).deleteOrder(any());
        verify(userService, never()).deleteUser(any());
        verify(productService, never()).deleteProduct(anyInt());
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

        verify(orderService, never()).deleteOrder(any());
        verify(userService, never()).deleteUser(any());
        verify(productService, never()).deleteProduct(anyInt());

        mockMvc.perform(post("/admin_pedidos/eliminar/1").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_pedidos"));
        verify(orderService).deleteOrder(1);

        mockMvc.perform(post("/admin_user/eliminar/2").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_user"));
        verify(userService).deleteUser(2);

        mockMvc.perform(post("/admin_producto/ProductDelete").param("id", "3").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"));
        verify(productService).deleteProduct(3);

        mockMvc.perform(post("/logout").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/?logout=true"))
                .andExpect(cookie().maxAge("JSESSIONID", 0));
    }

    @Test
    void adminCreateDelegatesToUserServiceAndRejectsDuplicateEmailWithoutLeadingSlashView() throws Exception {
        CustomUserDetail admin = adminUser();
        when(userService.createAdminUser(any(ClientDto.class)))
                .thenThrow(new DuplicateResourceException("El correo ya está registrado"));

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

        when(userService.createAdminUser(any(ClientDto.class)))
                .thenReturn(new UserResponseDto(10, "nuevo@test.com", "Nuevo Usuario", "USER"));

        mockMvc.perform(post("/create")
                        .with(user(admin))
                        .with(csrf())
                        .param("email", "Nuevo@Test.com")
                        .param("fullname", "Nuevo Usuario")
                        .param("role", "USER")
                        .param("password", "Password123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_user"));

        ArgumentCaptor<ClientDto> captor = ArgumentCaptor.forClass(ClientDto.class);
        verify(userService, times(2)).createAdminUser(captor.capture());
        ClientDto validRequest = captor.getAllValues().get(1);
        assertEquals("Nuevo@Test.com", validRequest.getEmail());
        assertEquals("Nuevo Usuario", validRequest.getFullname());
        assertEquals(Role.USER, validRequest.getRole());
    }

    @Test
    void adminDeleteUserHandlesResourceInUseExceptionWithFlashError() throws Exception {
        CustomUserDetail admin = adminUser();
        doThrow(new ResourceInUseException(
                "No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas."))
                .when(userService).deleteUser(77);

        mockMvc.perform(post("/admin_user/eliminar/77").with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_user"))
                .andExpect(flash().attributeExists("error"));
    }
}
