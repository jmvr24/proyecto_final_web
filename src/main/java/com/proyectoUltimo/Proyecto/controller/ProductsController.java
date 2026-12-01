package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ProductDto;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.service.ProductService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Admin MVC controller for managing catalog products under {@code /admin_producto}.
 */
@Controller
@RequestMapping("/admin_producto")
@PreAuthorize("hasAuthority('ADMIN')")
public class ProductsController {

    private static final Logger log = LoggerFactory.getLogger(ProductsController.class);

    private final ProductService productService;

    public ProductsController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Displays the list of catalog products in the admin panel.
     */
    @GetMapping
    public String showProductList(Model model) {
        List<Product> products = productService.findAllAscendingById();
        model.addAttribute("products", products);
        return "admin_producto";
    }

    /**
     * Displays the product creation form.
     */
    @GetMapping("/CreateProduct")
    public String showCreatePage(Model model) {
        model.addAttribute("productDto", new ProductDto());
        return "CreateProduct";
    }

    /**
     * Processes the product creation form.
     */
    @PostMapping("/CreateProduct")
    public String createPage(@Valid @ModelAttribute("productDto") ProductDto productDto,
            BindingResult result,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return "CreateProduct";
        }

        try {
            productService.createProduct(productDto, imagen);
        } catch (IllegalArgumentException ex) {
            result.addError(new FieldError("productDto", "imageFile", ex.getMessage()));
            return "CreateProduct";
        }

        redirectAttributes.addFlashAttribute("success", "Producto creado correctamente.");
        return "redirect:/admin_producto";
    }

    /**
     * Displays the edit form for an existing product.
     */
    @GetMapping("/EditProduct")
    public String showEditPage(Model model, @RequestParam int id, RedirectAttributes redirectAttributes) {
        Product product;
        try {
            product = productService.getById(id);
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin_producto";
        }

        model.addAttribute("product", product);

        ProductDto productDto = new ProductDto();
        productDto.setName(product.getName());
        productDto.setBrand(product.getBrand());
        productDto.setCategory(product.getCategory());
        productDto.setPrice(product.getPrice());
        productDto.setDescription(product.getDescription());
        productDto.setImageFile(product.getImageFileName());
        productDto.setQuantity(product.getQuantity());

        model.addAttribute("productDto", productDto);
        return "EditProduct";
    }

    /**
     * Processes updates for an existing product, preserving creation timestamp and
     * existing image when no replacement file is uploaded.
     */
    @PostMapping("/EditProduct")
    public String updateProduct(Model model,
            @RequestParam("productId") int id,
            @Valid @ModelAttribute("productDto") ProductDto productDto,
            BindingResult result,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            RedirectAttributes redirectAttributes) {
        Product product;
        try {
            product = productService.getById(id);
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin_producto";
        }

        model.addAttribute("product", product);

        if (result.hasErrors()) {
            return "EditProduct";
        }

        try {
            productService.updateProduct(id, productDto, imagen);
        } catch (IllegalArgumentException ex) {
            result.addError(new FieldError("productDto", "imageFile", ex.getMessage()));
            return "EditProduct";
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin_producto";
        } catch (RuntimeException ex) {
            log.error("Failed to update product id={}", id, ex);
            redirectAttributes.addFlashAttribute("error", "No se pudo actualizar el producto.");
            return "redirect:/admin_producto";
        }

        redirectAttributes.addFlashAttribute("success", "Producto actualizado correctamente.");
        return "redirect:/admin_producto";
    }

    /**
     * Deletes a product via {@link ProductService}, surfacing missing or referenced-record errors via flash messages.
     */
    @PostMapping("/ProductDelete")
    public String deleteProduct(@RequestParam int id, RedirectAttributes redirectAttributes) {
        try {
            productService.deleteProduct(id);
            redirectAttributes.addFlashAttribute("success", "Producto eliminado correctamente.");
        } catch (ResourceNotFoundException | ResourceInUseException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }

        return "redirect:/admin_producto";
    }
}
