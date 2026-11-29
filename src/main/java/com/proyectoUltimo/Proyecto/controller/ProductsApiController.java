package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.service.ImageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REST controller exposing JSON endpoints to list and delete catalog products.
 */
@RestController
@RequestMapping("/api/products")
public class ProductsApiController {

    private static final Logger log = LoggerFactory.getLogger(ProductsApiController.class);

    @Autowired
    private ProductsRepository repo;

    @Autowired
    private ImageService imageService;

    /**
     * Returns all products ordered by descending ID.
     */
    @GetMapping
    @Operation(summary = "Obtener todos los productos", description = "Devuelve la lista de todos los productos en orden descendente por ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de productos obtenida exitosamente"),
            @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public List<Product> getAllProducts() {
        return repo.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    /**
     * Deletes a product by ID from the database first, then removes its stored upload file.
     * Returns 409 Conflict if the product is referenced by existing orders.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Eliminar producto", description = "Elimina un producto específico según su ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto eliminado correctamente"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado"),
            @ApiResponse(responseCode = "409", description = "El producto está asociado a pedidos existentes"),
            @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<?> deleteProduct(@PathVariable int id) {
        Optional<Product> optionalProduct = repo.findById(id);
        if (optionalProduct.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Product product = optionalProduct.get();
        String imageFileName = product.getImageFileName();

        try {
            repo.delete(product);
            repo.flush();
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete product id={} via API due to existing references: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "No se puede eliminar el producto porque está asociado a pedidos existentes."));
        }

        try {
            imageService.delete(imageFileName);
        } catch (RuntimeException ex) {
            log.warn("Product id={} deleted via API, but failed to delete image '{}': {}",
                    id, imageFileName, ex.getMessage());
        }

        return ResponseEntity.ok().build();
    }
}

