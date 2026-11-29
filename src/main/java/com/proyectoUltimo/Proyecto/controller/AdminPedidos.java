package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Admin controller for listing and deleting customer orders.
 */
@Controller
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminPedidos {

    private static final Logger log = LoggerFactory.getLogger(AdminPedidos.class);

    @Autowired
    private OrderRepository orderRepository;

    /**
     * Lists all persisted orders in the admin view.
     */
    @GetMapping("/admin_pedidos")
    public String Pedidos(Model model) {
        List<Order> orders = orderRepository.findAll();
        model.addAttribute("orders", orders);
        return "admin_pedidos";
    }

    /**
     * Deletes an order by ID, surfacing referential integrity or missing-record errors via flash messages.
     */
    @PostMapping("/admin_pedidos/eliminar/{id}")
    public String eliminarPedido(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            orderRepository.deleteById(id);
            orderRepository.flush();
            redirectAttributes.addFlashAttribute("success", "Pedido eliminado correctamente.");
        } catch (EmptyResultDataAccessException ex) {
            log.warn("Attempted to delete non-existent order id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Pedido no encontrado.");
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete order id={} due to existing references: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("error",
                    "No se puede eliminar el pedido porque tiene registros asociados.");
        }

        return "redirect:/admin_pedidos";
    }
}