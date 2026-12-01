package com.proyectoUltimo.Proyecto.dto;

import com.proyectoUltimo.Proyecto.model.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable REST projection for catalog products decoupled from JPA entity proxies.
 */
public record ProductResponseDto(
        Integer id,
        String name,
        String brand,
        String category,
        BigDecimal price,
        String description,
        LocalDateTime createdAt,
        String imageFileName,
        Integer quantity
) {
    public static ProductResponseDto from(Product product) {
        return new ProductResponseDto(
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getCategory(),
                product.getPrice(),
                product.getDescription(),
                product.getCreatedAt(),
                product.getImageFileName(),
                product.getQuantity()
        );
    }
}
