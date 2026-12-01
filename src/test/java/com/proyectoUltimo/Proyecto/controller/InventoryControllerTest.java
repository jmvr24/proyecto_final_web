package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.configuration.SecurityConfig;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.service.CustomSuccesHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InventoryController.class)
@Import({ SecurityConfig.class, CustomSuccesHandler.class })
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductsRepository productsRepository;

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
    void rejectsZeroAndNegativeQuantitiesWithoutSaving() throws Exception {
        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "1")
                        .param("cantidad", "0")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("error"));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "1")
                        .param("cantidad", "-4")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("error"));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "1")
                        .param("cantidad", "0")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("error"));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "1")
                        .param("cantidad", "-2")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("error"));

        verify(productsRepository, never()).findById(any());
        verify(productsRepository, never()).save(any());
    }

    @Test
    void handlesNullStockSafelyOnIncreaseAndRejectsDecreaseOnNullStock() throws Exception {
        Product nullStockForIncrease = productWithStock(1, null);
        when(productsRepository.findById(1)).thenReturn(Optional.of(nullStockForIncrease));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "1")
                        .param("cantidad", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        assertThat(nullStockForIncrease.getQuantity()).isEqualTo(5);
        verify(productsRepository).save(nullStockForIncrease);

        Product nullStockForDecrease = productWithStock(2, null);
        when(productsRepository.findById(2)).thenReturn(Optional.of(nullStockForDecrease));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "2")
                        .param("cantidad", "1")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "No hay suficiente stock disponible para reducir."));

        assertThat(nullStockForDecrease.getQuantity()).isNull();
        verify(productsRepository, never()).save(nullStockForDecrease);
    }

    @Test
    void rejectsOverReductionWithoutSaving() throws Exception {
        Product product = productWithStock(3, 4);
        when(productsRepository.findById(3)).thenReturn(Optional.of(product));

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "3")
                        .param("cantidad", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "No hay suficiente stock disponible para reducir."));

        assertThat(product.getQuantity()).isEqualTo(4);
        verify(productsRepository, never()).save(any());
    }

    @Test
    void persistsUpdatedStockOnValidIncreaseAndDecrease() throws Exception {
        Product product = productWithStock(4, 10);
        when(productsRepository.findById(4)).thenReturn(Optional.of(product));

        mockMvc.perform(post("/admin_producto/inventario/aumentar")
                        .param("id", "4")
                        .param("cantidad", "3")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        assertThat(product.getQuantity()).isEqualTo(13);

        mockMvc.perform(post("/admin_producto/inventario/disminuir")
                        .param("id", "4")
                        .param("cantidad", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        assertThat(product.getQuantity()).isEqualTo(8);
        verify(productsRepository, times(2)).save(product);
    }

    @Test
    void handlesMissingProductGracefullyWithFlashError() throws Exception {
        when(productsRepository.findById(999)).thenReturn(Optional.empty());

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

        verify(productsRepository, never()).save(any());
    }
}
