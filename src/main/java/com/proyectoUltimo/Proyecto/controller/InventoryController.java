package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin controller for increasing and decreasing product inventory safely.
 */
@Controller
@RequestMapping("/admin_producto/inventario")
@PreAuthorize("hasAuthority('ADMIN')")
public class InventoryController {

    private static final Logger log = LoggerFactory.getLogger(InventoryController.class);

    private final ProductService productService;

    public InventoryController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Increases product stock by a positive integer quantity.
     */
    @PostMapping("/aumentar")
    public String aumentarStock(@RequestParam int id,
            @RequestParam(required = false) Integer cantidad,
            RedirectAttributes redirectAttributes) {
        try {
            productService.increaseStock(id, cantidad);
            redirectAttributes.addFlashAttribute("success", "Stock actualizado correctamente.");
        } catch (IllegalArgumentException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        } catch (DataAccessException ex) {
            log.error("Failed to increase stock for product id={}", id, ex);
            redirectAttributes.addFlashAttribute("error", "No se pudo actualizar el stock del producto.");
        }

        return "redirect:/admin_producto";
    }

    /**
     * Decreases product stock by a positive integer quantity without allowing negative inventory.
     */
    @PostMapping("/disminuir")
    public String disminuirStock(@RequestParam int id,
            @RequestParam(required = false) Integer cantidad,
            RedirectAttributes redirectAttributes) {
        try {
            productService.decreaseStock(id, cantidad);
            redirectAttributes.addFlashAttribute("success", "Stock actualizado correctamente.");
        } catch (IllegalArgumentException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        } catch (DataAccessException ex) {
            log.error("Failed to decrease stock for product id={}", id, ex);
            redirectAttributes.addFlashAttribute("error", "No se pudo actualizar el stock del producto.");
        }

        return "redirect:/admin_producto";
    }
}
