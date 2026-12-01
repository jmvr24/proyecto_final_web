package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
public class AdminPedidosController {

    private static final Logger log = LoggerFactory.getLogger(AdminPedidosController.class);

    private final OrderService orderService;

    public AdminPedidosController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * Lists all persisted orders in the admin view.
     */
    @GetMapping("/admin_pedidos")
    public String listarPedidos(Model model) {
        List<Order> orders = orderService.listAllOrders();
        model.addAttribute("orders", orders);
        return "admin_pedidos";
    }

    /**
     * Deletes an order by ID, surfacing referential integrity or missing-record errors via flash messages.
     */
    @PostMapping("/admin_pedidos/eliminar/{id}")
    public String eliminarPedido(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            orderService.deleteOrder(id);
            redirectAttributes.addFlashAttribute("success", "Pedido eliminado correctamente.");
        } catch (ResourceNotFoundException | ResourceInUseException ex) {
            log.warn("Could not delete order id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }

        return "redirect:/admin_pedidos";
    }
}
