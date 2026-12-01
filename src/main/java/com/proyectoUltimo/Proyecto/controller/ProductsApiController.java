package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ProductResponseDto;
import com.proyectoUltimo.Proyecto.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing JSON endpoints to list and delete catalog products.
 */
@RestController
@RequestMapping("/api/products")
public class ProductsApiController {

    private final ProductService productService;

    public ProductsApiController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Returns all products ordered by descending ID as immutable REST projections.
     */
    @GetMapping
    @Operation(summary = "Obtener todos los productos",
            description = "Devuelve la lista de todos los productos en orden descendente por ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de productos obtenida exitosamente"),
            @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public List<ProductResponseDto> getAllProducts() {
        return productService.findAllResponsesDescendingById();
    }

    /**
     * Deletes a product by ID from the database first, then removes its stored upload file.
     * Propagates 404 Not Found or 409 Conflict to {@link ApiExceptionHandler}.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Eliminar producto", description = "Elimina un producto específico según su ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Producto eliminado correctamente"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado"),
            @ApiResponse(responseCode = "409", description = "El producto está asociado a pedidos existentes"),
            @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<Void> deleteProduct(@PathVariable int id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
