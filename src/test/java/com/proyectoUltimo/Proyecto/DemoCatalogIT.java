package com.proyectoUltimo.Proyecto;

import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
class DemoCatalogIT {

    @Autowired
    private ProductsRepository productsRepository;

    @Autowired
    private Flyway flyway;

    @Test
    void demoProfileSeedsAllSixMenuCategoriesIdempotently() {
        List<Product> products = productsRepository.findAll();
        assertEquals(6, products.size(), "Demo profile must seed all 6 catalog dishes");

        Set<String> categories = products.stream()
                .map(Product::getCategory)
                .collect(Collectors.toSet());
        assertEquals(
                Set.of("Carnes", "Pollos", "Pescados", "Entradas", "Cazuelas", "Arroces"),
                categories,
                "Demo catalog must cover every storefront menu category");

        Set<String> names = products.stream()
                .map(Product::getName)
                .collect(Collectors.toSet());
        assertTrue(names.containsAll(Set.of(
                "Parrillada Campestre",
                "Pollo Entero Cabaña",
                "Bocachico Viudo",
                "Mollejas Fritas",
                "Cazuela de Mariscos",
                "Arroz con Pollo")));

        assertTrue(
                products.stream().allMatch(p -> p.getImageFileName() != null && p.getImageFileName().startsWith("/images/")),
                "All demo dishes must reference versioned static images under /images/");

        flyway.migrate();
        assertEquals(6, productsRepository.count(), "Repeatable demo seed must remain idempotent");
    }
}
