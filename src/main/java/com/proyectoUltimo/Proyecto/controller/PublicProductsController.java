package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * Public catalog controller serving the customer-facing menu under {@code /producto}.
 */
@Controller
@RequestMapping("/producto")
public class PublicProductsController {

    private final ProductService productService;

    public PublicProductsController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Renders all catalog products ordered by descending ID.
     *
     * @param model view model
     * @return view name {@code "producto"}
     */
    @GetMapping
    public String showPublicProducts(Model model) {
        List<Product> products = productService.findAllDescendingById();
        model.addAttribute("products", products);
        return "producto";
    }
}
