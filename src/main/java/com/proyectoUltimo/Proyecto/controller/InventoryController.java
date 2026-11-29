package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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

    @Autowired
    private ProductsRepository repo;

    /**
     * Increases product stock by a positive integer quantity.
     */
    @PostMapping("/aumentar")
    public String aumentarStock(@RequestParam int id,
            @RequestParam(required = false) Integer cantidad,
            RedirectAttributes redirectAttributes) {
        if (cantidad == null || cantidad < 1) {
            redirectAttributes.addFlashAttribute("error", "La cantidad debe ser al menos 1.");
            return "redirect:/admin_producto";
        }

        Product product = repo.findById(id).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("error", "Producto no encontrado.");
            return "redirect:/admin_producto";
        }

        int currentStock = product.getQuantity() != null ? product.getQuantity() : 0;
        long updatedStock = (long) currentStock + cantidad;
        if (updatedStock > Integer.MAX_VALUE) {
            redirectAttributes.addFlashAttribute("error", "La cantidad solicitada supera el límite permitido.");
            return "redirect:/admin_producto";
        }

        product.setQuantity((int) updatedStock);
        try {
            repo.save(product);
            redirectAttributes.addFlashAttribute("success", "Stock actualizado correctamente.");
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
        if (cantidad == null || cantidad < 1) {
            redirectAttributes.addFlashAttribute("error", "La cantidad debe ser al menos 1.");
            return "redirect:/admin_producto";
        }

        Product product = repo.findById(id).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("error", "Producto no encontrado.");
            return "redirect:/admin_producto";
        }

        int currentStock = product.getQuantity() != null ? product.getQuantity() : 0;
        if (cantidad > currentStock) {
            redirectAttributes.addFlashAttribute("error", "No hay suficiente stock disponible para reducir.");
            return "redirect:/admin_producto";
        }

        product.setQuantity(currentStock - cantidad);
        try {
            repo.save(product);
            redirectAttributes.addFlashAttribute("success", "Stock actualizado correctamente.");
        } catch (DataAccessException ex) {
            log.error("Failed to decrease stock for product id={}", id, ex);
            redirectAttributes.addFlashAttribute("error", "No se pudo actualizar el stock del producto.");
        }

        return "redirect:/admin_producto";
    }
}
