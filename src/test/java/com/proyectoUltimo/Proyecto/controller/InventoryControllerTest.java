package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.configuration.SecurityConfig;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.service.CustomSuccessHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryController.class)
@Import({ SecurityConfig.class, CustomSuccessHandler.class })
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static CustomUserDetail adminUser() {
        return new CustomUserDetail(new User("admin@test.com", "hash", Role.ADMIN, "Admin Demo"));
    }

    private static Product productWithStock(int id, Integer quantity) {
        Product product = new Product();
        product.setId(id);
        product.setName("Arroz con Pollo");
        product.setQuantity(quantity);
        return product;
    }

    @Test
    void rejectsZeroAndNegativeQuantitiesWithFlashError() throws Exception {
        when(productService.increaseStock(1, 0))
                .thenThrow(new IllegalArgumentException("La cantidad debe ser al menos 1."));
        when(productService.increaseStock(1, -4))
                .thenThrow(new IllegalArgumentException("La cantidad debe ser al menos 1."));
        when(productService.decreaseStock(1, 0))
                .thenThrow(new IllegalArgumentException("La cantidad debe ser al menos 1."));
        when(productService.decreaseStock(1, -2))
                .thenThrow(new IllegalArgumentException("La cantidad debe ser al menos 1."));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "1")
                        .param("cantidad", "0")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "La cantidad debe ser al menos 1."));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "1")
                        .param("cantidad", "-4")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "La cantidad debe ser al menos 1."));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "1")
                        .param("cantidad", "0")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "La cantidad debe ser al menos 1."));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "1")
                        .param("cantidad", "-2")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "La cantidad debe ser al menos 1."));
    }

    @Test
    void rejectsOverReductionWithFlashError() throws Exception {
        when(productService.decreaseStock(3, 5))
                .thenThrow(new IllegalArgumentException("No hay suficiente stock disponible para reducir."));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "3")
                        .param("cantidad", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "No hay suficiente stock disponible para reducir."));
    }

    @Test
    void redirectsWithSuccessOnValidIncreaseAndDecrease() throws Exception {
        when(productService.increaseStock(4, 3)).thenReturn(productWithStock(4, 13));
        when(productService.decreaseStock(4, 5)).thenReturn(productWithStock(4, 8));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "4")
                        .param("cantidad", "3")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "4")
                        .param("cantidad", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        verify(productService).increaseStock(4, 3);
        verify(productService).decreaseStock(4, 5);
    }

    @Test
    void handlesMissingProductAndDataAccessExceptionGracefullyWithFlashError() throws Exception {
        when(productService.increaseStock(999, 2))
                .thenThrow(new ResourceNotFoundException("Producto no encontrado."));
        when(productService.decreaseStock(999, 2))
                .thenThrow(new ResourceNotFoundException("Producto no encontrado."));
        when(productService.increaseStock(888, 2))
                .thenThrow(new DataAccessResourceFailureException("DB down"));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "999")
                        .param("cantidad", "2")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "Producto no encontrado."));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "999")
                        .param("cantidad", "2")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "Producto no encontrado."));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "888")
                        .param("cantidad", "2")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "No se pudo actualizar el stock del producto."));
    }
}
