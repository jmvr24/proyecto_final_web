package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ProductDto;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.service.ImageService;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Admin MVC controller for managing catalog products under {@code /admin_producto}.
 */
@Controller
@RequestMapping("/admin_producto")
@PreAuthorize("hasAuthority('ADMIN')")
public class ProductsController {

    private static final Logger log = LoggerFactory.getLogger(ProductsController.class);

    @Autowired
    private ProductsRepository repo;

    @Autowired
    private ImageService imageService;

    /**
     * Displays the list of catalog products in the admin panel.
     */
    @GetMapping
    public String showProductList(Model model) {
        List<Product> products = repo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        model.addAttribute("products", products);
        return "admin_producto";
    }

    /**
     * Displays the product creation form.
     */
    @GetMapping("/CreateProduct")
    public String showCreatePage(Model model) {
        ProductDto productDto = new ProductDto();
        model.addAttribute("productDto", productDto);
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

        if (imagen != null && !imagen.isEmpty()) {
            try {
                String url = imageService.save(imagen);
                productDto.setImageFile(url);
            } catch (IllegalArgumentException ex) {
                result.addError(new FieldError("productDto", "imageFile", ex.getMessage()));
                return "CreateProduct";
            }
        }

        Product product = new Product();
        product.setName(productDto.getName());
        product.setBrand(productDto.getBrand());
        product.setCategory(productDto.getCategory());
        product.setPrice(productDto.getPrice());
        product.setDescription(productDto.getDescription());
        product.setCreatedAt(LocalDateTime.now());
        product.setImageFileName(productDto.getImageFile());
        product.setQuantity(productDto.getQuantity());

        repo.save(product);
        redirectAttributes.addFlashAttribute("success", "Producto creado correctamente.");
        return "redirect:/admin_producto";
    }

    /**
     * Displays the edit form for an existing product.
     */
    @GetMapping("/EditProduct")
    public String ShowEditPage(Model model, @RequestParam int id, RedirectAttributes redirectAttributes) {
        Product product = repo.findById(id).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("error", "Producto no encontrado.");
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

        Product product = repo.findById(id).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("error", "Producto no encontrado.");
            return "redirect:/admin_producto";
        }

        model.addAttribute("product", product);

        if (result.hasErrors()) {
            return "EditProduct";
        }

        String oldImageFileName = product.getImageFileName();
        String newImageFileName = null;
        if (imagen != null && !imagen.isEmpty()) {
            try {
                newImageFileName = imageService.save(imagen);
            } catch (IllegalArgumentException ex) {
                result.addError(new FieldError("productDto", "imageFile", ex.getMessage()));
                return "EditProduct";
            }
        }

        product.setName(productDto.getName());
        product.setBrand(productDto.getBrand());
        product.setCategory(productDto.getCategory());
        product.setPrice(productDto.getPrice());
        product.setDescription(productDto.getDescription());
        product.setQuantity(productDto.getQuantity());
        if (newImageFileName != null) {
            product.setImageFileName(newImageFileName);
        }

        try {
            repo.save(product);
        } catch (RuntimeException ex) {
            log.error("Failed to update product id={}", id, ex);
            if (newImageFileName != null) {
                try {
                    imageService.delete(newImageFileName);
                } catch (RuntimeException cleanupEx) {
                    log.warn("Failed to clean up uploaded image '{}' after update failure for product id={}: {}",
                            newImageFileName, id, cleanupEx.getMessage());
                }
            }
            redirectAttributes.addFlashAttribute("error", "No se pudo actualizar el producto.");
            return "redirect:/admin_producto";
        }

        if (newImageFileName != null && oldImageFileName != null && !oldImageFileName.equals(newImageFileName)) {
            try {
                imageService.delete(oldImageFileName);
            } catch (RuntimeException ex) {
                log.warn("Product id={} updated, but failed to delete replaced image '{}': {}",
                        id, oldImageFileName, ex.getMessage());
            }
        }

        redirectAttributes.addFlashAttribute("success", "Producto actualizado correctamente.");
        return "redirect:/admin_producto";
    }

    /**
     * Deletes a product from the database first, then removes its uploaded image file
     * only after the database deletion commits/flushes cleanly.
     */
    @PostMapping("/ProductDelete")
    public String deleteProduct(@RequestParam int id, RedirectAttributes redirectAttributes) {
        Product product = repo.findById(id).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("error", "Producto no encontrado.");
            return "redirect:/admin_producto";
        }

        String imageFileName = product.getImageFileName();
        try {
            repo.delete(product);
            repo.flush();
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete product id={} due to existing order references: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("error",
                    "No se puede eliminar el producto porque está asociado a pedidos existentes.");
            return "redirect:/admin_producto";
        }

        try {
            imageService.delete(imageFileName);
        } catch (RuntimeException ex) {
            log.warn("Product id={} deleted from database, but failed to delete image '{}': {}",
                    id, imageFileName, ex.getMessage());
        }

        redirectAttributes.addFlashAttribute("success", "Producto eliminado correctamente.");
        return "redirect:/admin_producto";
    }
}
