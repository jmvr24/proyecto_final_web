package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.configuration.SecurityConfig;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.service.CustomSuccesHandler;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.ImageService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = { ProductsController.class, ProductsApiController.class })
@Import({ SecurityConfig.class, CustomSuccesHandler.class })
class ProductsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductsRepository productsRepository;

    @MockitoBean
    private ImageService imageService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static CustomUserDetail adminUser() {
        return new CustomUserDetail(new User("admin@test.com", "hash", Role.ADMIN, "Admin Demo"));
    }

    private static Product sampleProduct(int id, LocalDateTime createdAt, String imageFileName, Integer quantity) {
        Product product = new Product();
        product.setId(id);
        product.setName("Bandeja Paisa");
        product.setBrand("Casa");
        product.setCategory("Carnes");
        product.setPrice(new BigDecimal("25000.00"));
        product.setDescription("Plato típico colombiano tradicional completo");
        product.setCreatedAt(createdAt);
        product.setImageFileName(imageFileName);
        product.setQuantity(quantity);
        return product;
    }

    @Test
    void updateProductWithValidationErrorsReturnsEditProductViewWithFieldErrors() throws Exception {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 10, 12, 30);
        Product existing = sampleProduct(1, createdAt, "/uploads/existing.png", 5);
        when(productsRepository.findById(1)).thenReturn(Optional.of(existing));

        MockMultipartFile emptyImage = new MockMultipartFile(
                "imagen", "", "application/octet-stream", new byte[0]);

        mockMvc.perform(multipart("/admin_producto/EditProduct")
                        .file(emptyImage)
                        .param("productId", "1")
                        .param("name", "")
                        .param("brand", "Casa")
                        .param("category", "Carnes")
                        .param("price", "0")
                        .param("description", "Corta")
                        .param("quantity", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("EditProduct"))
                .andExpect(model().attributeExists("product"))
                .andExpect(model().attributeHasFieldErrors("productDto", "name", "price", "description"));

        verify(productsRepository, never()).save(any());
        verify(imageService, never()).save(any());
        verify(imageService, never()).delete(any());
    }

    @Test
    void updateProductWithoutNewImagePreservesCreatedAtAndExistingImage() throws Exception {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2025, 1, 10, 12, 30);
        Product existing = sampleProduct(1, originalCreatedAt, "/uploads/existing.png", 5);
        when(productsRepository.findById(1)).thenReturn(Optional.of(existing));

        MockMultipartFile emptyImage = new MockMultipartFile(
                "imagen", "", "application/octet-stream", new byte[0]);

        mockMvc.perform(multipart("/admin_producto/EditProduct")
                        .file(emptyImage)
                        .param("productId", "1")
                        .param("name", "Bandeja Especial")
                        .param("brand", "Avenida Rivera")
                        .param("category", "Carnes")
                        .param("price", "28500.50")
                        .param("description", "Plato típico colombiano renovado y abundante")
                        .param("quantity", "8")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productsRepository).save(captor.capture());

        Product saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Bandeja Especial");
        assertThat(saved.getPrice()).isEqualByComparingTo("28500.50");
        assertThat(saved.getQuantity()).isEqualTo(8);
        assertThat(saved.getCreatedAt()).isEqualTo(originalCreatedAt);
        assertThat(saved.getImageFileName()).isEqualTo("/uploads/existing.png");

        verify(imageService, never()).save(any());
        verify(imageService, never()).delete(any());
    }

    @Test
    void updateProductWithNewImageSavesUpdatedProductThenDeletesReplacedImage() throws Exception {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2025, 2, 14, 18, 0);
        Product existing = sampleProduct(2, originalCreatedAt, "/uploads/old-image.png", 10);
        when(productsRepository.findById(2)).thenReturn(Optional.of(existing));
        when(imageService.save(any())).thenReturn("/uploads/new-image.png");

        MockMultipartFile newImage = new MockMultipartFile(
                "imagen", "new.png", "image/png", new byte[] { 1, 2, 3, 4 });

        mockMvc.perform(multipart("/admin_producto/EditProduct")
                        .file(newImage)
                        .param("productId", "2")
                        .param("name", "Cazuela de Mariscos")
                        .param("brand", "Avenida Rivera")
                        .param("category", "Cazuelas")
                        .param("price", "32000.00")
                        .param("description", "Cazuela artesanal con mariscos frescos")
                        .param("quantity", "12")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        InOrder inOrder = inOrder(productsRepository, imageService);
        inOrder.verify(productsRepository).save(existing);
        inOrder.verify(imageService).delete("/uploads/old-image.png");

        assertThat(existing.getImageFileName()).isEqualTo("/uploads/new-image.png");
        assertThat(existing.getCreatedAt()).isEqualTo(originalCreatedAt);
    }

    @Test
    void deleteProductOnDataIntegrityViolationSetsFlashErrorAndNeverDeletesImage() throws Exception {
        Product product = sampleProduct(5, LocalDateTime.of(2025, 3, 1, 9, 0), "/uploads/referenced.png", 3);
        when(productsRepository.findById(5)).thenReturn(Optional.of(product));
        doThrow(new DataIntegrityViolationException("FK order_items")).when(productsRepository).flush();

        mockMvc.perform(post("/admin_producto/ProductDelete")
                        .param("id", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error",
                        "No se puede eliminar el producto porque está asociado a pedidos existentes."));

        verify(productsRepository).delete(product);
        verify(productsRepository).flush();
        verify(imageService, never()).delete(any());
    }

    @Test
    void deleteProductDeletesImageOnlyAfterDatabaseFlushSucceeds() throws Exception {
        Product product = sampleProduct(6, LocalDateTime.of(2025, 3, 2, 9, 0), "/uploads/deletable.png", 3);
        when(productsRepository.findById(6)).thenReturn(Optional.of(product));

        mockMvc.perform(post("/admin_producto/ProductDelete")
                        .param("id", "6")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        InOrder inOrder = inOrder(productsRepository, imageService);
        inOrder.verify(productsRepository).delete(product);
        inOrder.verify(productsRepository).flush();
        inOrder.verify(imageService).delete("/uploads/deletable.png");
    }

    @Test
    void apiDeleteProductReturnsConflictAndNeverDeletesImageOnDataIntegrityViolation() throws Exception {
        Product product = sampleProduct(7, LocalDateTime.of(2025, 3, 3, 9, 0), "/uploads/api-ref.png", 2);
        when(productsRepository.findById(7)).thenReturn(Optional.of(product));
        doThrow(new DataIntegrityViolationException("FK order_items")).when(productsRepository).flush();

        mockMvc.perform(delete("/api/products/7")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(
                        "No se puede eliminar el producto porque está asociado a pedidos existentes."));

        verify(imageService, never()).delete(any());
    }

    @Test
    void adminProductListRendersSafelyWithZeroStockAndNullCreatedAt() throws Exception {
        Product zeroStockProduct = sampleProduct(10, null, "/images/sample.png", 0);
        when(productsRepository.findAll(any(Sort.class))).thenReturn(List.of(zeroStockProduct));

        mockMvc.perform(get("/admin_producto").with(user(adminUser())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("max=\"0\""))))
                .andExpect(content().string(containsString("disabled=\"disabled\"")));
    }
}
