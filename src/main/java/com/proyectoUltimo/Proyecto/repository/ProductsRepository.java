package com.proyectoUltimo.Proyecto.repository;

import com.proyectoUltimo.Proyecto.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repository for Product entities, including atomic conditional stock updates.
 */
@Repository
public interface ProductsRepository extends JpaRepository<Product, Integer> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = p.quantity - :qty WHERE p.id = :id AND p.quantity IS NOT NULL AND p.quantity >= :qty")
    int decrementStockIfAvailable(@Param("id") Integer id, @Param("qty") int qty);
}
