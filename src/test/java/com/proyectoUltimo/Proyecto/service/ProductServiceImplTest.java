package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.ProductDto;
import com.proyectoUltimo.Proyecto.dto.ProductResponseDto;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductsRepository productsRepository;

    @Mock
    private ImageService imageService;

    @InjectMocks
    private ProductServiceImpl productService;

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

    private static ProductDto sampleProductDto() {
        ProductDto dto = new ProductDto();
        dto.setName("Cazuela de Mariscos");
        dto.setBrand("Avenida Rivera");
        dto.setCategory("Cazuelas");
        dto.setPrice(new BigDecimal("32000.00"));
        dto.setDescription("Cazuela artesanal con mariscos frescos");
        dto.setQuantity(12);
        return dto;
    }

    @Test
    void findAllResponsesDescendingByIdMapsProductsToDtos() {
        Product product = sampleProduct(9, LocalDateTime.of(2025, 4, 1, 10, 0), "/uploads/p9.png", 6);
        when(productsRepository.findAll(Sort.by(Sort.Direction.DESC, "id"))).thenReturn(List.of(product));

        List<ProductResponseDto> responses = productService.findAllResponsesDescendingById();

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).id()).isEqualTo(9);
        assertThat(responses.get(0).name()).isEqualTo("Bandeja Paisa");
        assertThat(responses.get(0).price()).isEqualByComparingTo("25000.00");
    }

    @Test
    void createProductCleansUpUploadedImageWhenSaveFails() {
        ProductDto dto = sampleProductDto();
        MockMultipartFile image = new MockMultipartFile("imagen", "dish.png", "image/png", new byte[] { 1, 2, 3 });
        when(imageService.save(image)).thenReturn("/uploads/new-create.png");
        when(productsRepository.save(any(Product.class))).thenThrow(new RuntimeException("DB error"));

        assertThatThrownBy(() -> productService.createProduct(dto, image))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("DB error");

        verify(imageService).delete("/uploads/new-create.png");
    }

    @Test
    void updateProductWithoutNewImagePreservesCreatedAtAndExistingImage() {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2025, 1, 10, 12, 30);
        Product existing = sampleProduct(1, originalCreatedAt, "/uploads/existing.png", 5);
        when(productsRepository.findById(1)).thenReturn(Optional.of(existing));
        when(productsRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductDto dto = sampleProductDto();
        dto.setName("Bandeja Especial");
        dto.setPrice(new BigDecimal("28500.50"));
        dto.setQuantity(8);
        MockMultipartFile emptyImage = new MockMultipartFile("imagen", "", "application/octet-stream", new byte[0]);

        Product saved = productService.updateProduct(1, dto, emptyImage);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productsRepository).save(captor.capture());
        assertThat(saved.getName()).isEqualTo("Bandeja Especial");
        assertThat(saved.getPrice()).isEqualByComparingTo("28500.50");
        assertThat(saved.getQuantity()).isEqualTo(8);
        assertThat(saved.getCreatedAt()).isEqualTo(originalCreatedAt);
        assertThat(saved.getImageFileName()).isEqualTo("/uploads/existing.png");

        verifyNoInteractions(imageService);
    }

    @Test
    void updateProductWithNewImageSavesUpdatedProductThenDeletesReplacedImage() {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2025, 2, 14, 18, 0);
        Product existing = sampleProduct(2, originalCreatedAt, "/uploads/old-image.png", 10);
        when(productsRepository.findById(2)).thenReturn(Optional.of(existing));
        when(imageService.save(any())).thenReturn("/uploads/new-image.png");
        when(productsRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        MockMultipartFile newImage = new MockMultipartFile("imagen", "new.png", "image/png", new byte[] { 1, 2, 3, 4 });

        Product updated = productService.updateProduct(2, sampleProductDto(), newImage);

        InOrder inOrder = inOrder(productsRepository, imageService);
        inOrder.verify(productsRepository).save(existing);
        inOrder.verify(imageService).delete("/uploads/old-image.png");

        assertThat(updated.getImageFileName()).isEqualTo("/uploads/new-image.png");
        assertThat(updated.getCreatedAt()).isEqualTo(originalCreatedAt);
    }

    @Test
    void updateProductCleansUpNewlyUploadedImageAndKeepsOldImageWhenSaveFails() {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2025, 2, 14, 18, 0);
        Product existing = sampleProduct(2, originalCreatedAt, "/uploads/old-image.png", 10);
        when(productsRepository.findById(2)).thenReturn(Optional.of(existing));
        when(imageService.save(any())).thenReturn("/uploads/new-image.png");
        when(productsRepository.save(any(Product.class))).thenThrow(new RuntimeException("DB write failed"));

        MockMultipartFile newImage = new MockMultipartFile("imagen", "new.png", "image/png", new byte[] { 1, 2, 3, 4 });

        assertThatThrownBy(() -> productService.updateProduct(2, sampleProductDto(), newImage))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("DB write failed");

        verify(imageService).delete("/uploads/new-image.png");
        verify(imageService, never()).delete("/uploads/old-image.png");
    }

    @Test
    void deleteProductDeletesImageOnlyAfterDatabaseFlushSucceeds() {
        Product product = sampleProduct(6, LocalDateTime.of(2025, 3, 2, 9, 0), "/uploads/deletable.png", 3);
        when(productsRepository.findById(6)).thenReturn(Optional.of(product));

        productService.deleteProduct(6);

        InOrder inOrder = inOrder(productsRepository, imageService);
        inOrder.verify(productsRepository).delete(product);
        inOrder.verify(productsRepository).flush();
        inOrder.verify(imageService).delete("/uploads/deletable.png");
    }

    @Test
    void deleteProductOnDataIntegrityViolationThrowsResourceInUseAndNeverDeletesImage() {
        Product product = sampleProduct(5, LocalDateTime.of(2025, 3, 1, 9, 0), "/uploads/referenced.png", 3);
        when(productsRepository.findById(5)).thenReturn(Optional.of(product));
        doThrow(new DataIntegrityViolationException("FK order_items")).when(productsRepository).flush();

        assertThatThrownBy(() -> productService.deleteProduct(5))
                .isInstanceOf(ResourceInUseException.class)
                .hasMessage("No se puede eliminar el producto porque está asociado a pedidos existentes.");

        verify(productsRepository).delete(product);
        verify(productsRepository).flush();
        verify(imageService, never()).delete(any());
    }

    @Test
    void deleteProductThrowsResourceNotFoundWhenMissing() {
        when(productsRepository.findById(404)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.deleteProduct(404))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Producto no encontrado.");

        verify(productsRepository, never()).delete(any());
        verifyNoInteractions(imageService);
    }

    @Test
    void increaseStockValidatesBoundsHandlesNullStockAndPreventsIntegerOverflow() {
        assertThatThrownBy(() -> productService.increaseStock(1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad debe ser al menos 1.");
        assertThatThrownBy(() -> productService.increaseStock(1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad debe ser al menos 1.");
        assertThatThrownBy(() -> productService.increaseStock(1, -4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad debe ser al menos 1.");
        verify(productsRepository, never()).findById(any());

        Product nullStockProduct = sampleProduct(1, null, null, null);
        when(productsRepository.findById(1)).thenReturn(Optional.of(nullStockProduct));
        when(productsRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product increased = productService.increaseStock(1, 5);
        assertThat(increased.getQuantity()).isEqualTo(5);

        Product maxStockProduct = sampleProduct(2, null, null, Integer.MAX_VALUE);
        when(productsRepository.findById(2)).thenReturn(Optional.of(maxStockProduct));

        assertThatThrownBy(() -> productService.increaseStock(2, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad solicitada supera el límite permitido.");

        when(productsRepository.findById(999)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.increaseStock(999, 2))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Producto no encontrado.");
    }

    @Test
    void decreaseStockValidatesBoundsRejectsNullStockAndOverReduction() {
        assertThatThrownBy(() -> productService.decreaseStock(1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad debe ser al menos 1.");
        assertThatThrownBy(() -> productService.decreaseStock(1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad debe ser al menos 1.");
        assertThatThrownBy(() -> productService.decreaseStock(1, -2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La cantidad debe ser al menos 1.");
        verify(productsRepository, never()).findById(any());

        Product nullStockProduct = sampleProduct(2, null, null, null);
        when(productsRepository.findById(2)).thenReturn(Optional.of(nullStockProduct));

        assertThatThrownBy(() -> productService.decreaseStock(2, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No hay suficiente stock disponible para reducir.");
        assertThat(nullStockProduct.getQuantity()).isNull();
        verify(productsRepository, never()).save(nullStockProduct);

        Product lowStockProduct = sampleProduct(3, null, null, 4);
        when(productsRepository.findById(3)).thenReturn(Optional.of(lowStockProduct));

        assertThatThrownBy(() -> productService.decreaseStock(3, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No hay suficiente stock disponible para reducir.");
        assertThat(lowStockProduct.getQuantity()).isEqualTo(4);
        verify(productsRepository, never()).save(lowStockProduct);

        when(productsRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        Product reduced = productService.decreaseStock(3, 3);
        assertThat(reduced.getQuantity()).isEqualTo(1);
        verify(productsRepository).save(lowStockProduct);

        when(productsRepository.findById(999)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.decreaseStock(999, 1))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Producto no encontrado.");
    }
}
