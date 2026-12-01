package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.ProductDto;
import com.proyectoUltimo.Proyecto.dto.ProductResponseDto;
import com.proyectoUltimo.Proyecto.model.Product;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Contract for catalog product queries, lifecycle mutations, and inventory adjustments.
 */
public interface ProductService {

    /**
     * Lists all catalog products ordered by ascending ID.
     */
    List<Product> findAllAscendingById();

    /**
     * Lists all catalog products ordered by descending ID.
     */
    List<Product> findAllDescendingById();

    /**
     * Lists all catalog products as REST projections ordered by descending ID.
     */
    List<ProductResponseDto> findAllResponsesDescendingById();

    /**
     * Loads a product by ID or throws {@link com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException}.
     */
    Product getById(int id);

    /**
     * Creates a new product, saving an optional uploaded image and cleaning it up if persistence fails.
     */
    Product createProduct(ProductDto dto, MultipartFile image);

    /**
     * Updates an existing product while preserving creation timestamp and deleting replaced images only after save succeeds.
     */
    Product updateProduct(int id, ProductDto dto, MultipartFile image);

    /**
     * Deletes a product from the database first and removes its uploaded image only after the flush succeeds.
     */
    void deleteProduct(int id);

    /**
     * Increases product stock by a positive quantity with overflow protection.
     */
    Product increaseStock(int id, Integer cantidad);

    /**
     * Decreases product stock by a positive quantity without allowing negative stock.
     */
    Product decreaseStock(int id, Integer cantidad);
}
