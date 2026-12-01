package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.configuration.SecurityConfig;
import com.proyectoUltimo.Proyecto.dto.ProductDto;
import com.proyectoUltimo.Proyecto.dto.ProductResponseDto;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = { ProductsController.class, ProductsApiController.class })
@Import({ SecurityConfig.class, CustomSuccessHandler.class, ApiExceptionHandler.class })
class ProductsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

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
        when(productService.getById(1)).thenReturn(existing);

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

        verify(productService, never()).updateProduct(eq(1), any(ProductDto.class), any());
    }

    @Test
    void updateProductWithValidPayloadDelegatesToServiceAndRedirects() throws Exception {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2025, 2, 14, 18, 0);
        Product existing = sampleProduct(2, originalCreatedAt, "/uploads/old-image.png", 10);
        when(productService.getById(2)).thenReturn(existing);
        when(productService.updateProduct(eq(2), any(ProductDto.class), any())).thenReturn(existing);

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

        verify(productService).updateProduct(eq(2), any(ProductDto.class), any());
    }

    @Test
    void updateProductWithInvalidImageReturnsEditProductViewWithImageFieldError() throws Exception {
        Product existing = sampleProduct(3, LocalDateTime.of(2025, 2, 14, 18, 0), "/uploads/old.png", 4);
        when(productService.getById(3)).thenReturn(existing);
        when(productService.updateProduct(eq(3), any(ProductDto.class), any()))
                .thenThrow(new IllegalArgumentException("Formato de imagen no permitido."));

        MockMultipartFile invalidImage = new MockMultipartFile(
                "imagen", "evil.svg", "image/svg+xml", "<svg></svg>".getBytes());

        mockMvc.perform(multipart("/admin_producto/EditProduct")
                        .file(invalidImage)
                        .param("productId", "3")
                        .param("name", "Cazuela de Mariscos")
                        .param("brand", "Avenida Rivera")
                        .param("category", "Cazuelas")
                        .param("price", "32000.00")
                        .param("description", "Cazuela artesanal con mariscos frescos")
                        .param("quantity", "12")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("EditProduct"))
                .andExpect(model().attributeHasFieldErrors("productDto", "imageFile"));
    }

    @Test
    void deleteProductHandlesResourceInUseNotFoundAndSuccess() throws Exception {
        doThrow(new ResourceInUseException(
                "No se puede eliminar el producto porque está asociado a pedidos existentes."))
                .when(productService).deleteProduct(5);
        doThrow(new ResourceNotFoundException("Producto no encontrado."))
                .when(productService).deleteProduct(404);

        mockMvc.perform(post("/admin_producto/ProductDelete")
                        .param("id", "5")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error",
                        "No se puede eliminar el producto porque está asociado a pedidos existentes."));

        mockMvc.perform(post("/admin_producto/ProductDelete")
                        .param("id", "404")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attribute("error", "Producto no encontrado."));

        mockMvc.perform(post("/admin_producto/ProductDelete")
                        .param("id", "6")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin_producto"))
                .andExpect(flash().attributeExists("success"));

        verify(productService).deleteProduct(6);
    }

    @Test
    void apiGetAndDeleteProductReturnExpectedStatusesAndPayloads() throws Exception {
        Product product = sampleProduct(7, LocalDateTime.of(2025, 3, 3, 9, 0), "/uploads/api-ref.png", 2);
        when(productService.findAllResponsesDescendingById()).thenReturn(List.of(ProductResponseDto.from(product)));
        doThrow(new ResourceInUseException(
                "No se puede eliminar el producto porque está asociado a pedidos existentes."))
                .when(productService).deleteProduct(7);
        doThrow(new ResourceNotFoundException("Producto no encontrado."))
                .when(productService).deleteProduct(999);

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].name").value("Bandeja Paisa"));

        mockMvc.perform(delete("/api/products/7")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(
                        "No se puede eliminar el producto porque está asociado a pedidos existentes."));

        mockMvc.perform(delete("/api/products/999")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Producto no encontrado."));

        mockMvc.perform(delete("/api/products/8")
                        .with(user(adminUser()))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(productService).deleteProduct(8);
    }

    @Test
    void adminProductListRendersSafelyWithZeroStockAndNullCreatedAt() throws Exception {
        Product zeroStockProduct = sampleProduct(10, null, "/images/sample.png", 0);
        when(productService.findAllAscendingById()).thenReturn(List.of(zeroStockProduct));

        mockMvc.perform(get("/admin_producto").with(user(adminUser())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("max=\"0\""))))
                .andExpect(content().string(containsString("disabled=\"disabled\"")));
    }
}
