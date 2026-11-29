package com.proyectoUltimo.Proyecto.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyectoUltimo.Proyecto.dto.CartItemRequest;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderItem;
import com.proyectoUltimo.Proyecto.model.PaymentForm;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.CheckoutService;
import com.proyectoUltimo.Proyecto.service.CheckoutValidationException;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;

/**
 * Controller managing the academic sandbox checkout flow and order confirmation.
 * Delegates transactional pricing, stock locking, and persistence to CheckoutService,
 * and enforces order ownership on confirmation views.
 */
@Controller
public class ProductsPagoController {

    private static final Logger log = LoggerFactory.getLogger(ProductsPagoController.class);
    private static final TypeReference<List<CartItemRequest>> CART_LIST_TYPE = new TypeReference<>() {};

    private final CheckoutService checkoutService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public ProductsPagoController(CheckoutService checkoutService,
                                  UserRepository userRepository,
                                  OrderRepository orderRepository,
                                  ObjectMapper objectMapper) {
        this.checkoutService = checkoutService;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Displays the sandbox checkout page.
     */
    @GetMapping("/pago")
    public String showPaymentForm(Model model, Authentication authentication) {
        User user = resolveAuthenticatedUser(authentication);
        model.addAttribute("paymentForm", new PaymentForm());
        model.addAttribute("user", user);
        return "pago";
    }

    /**
     * Validates shipping details and delegates transactional order creation to CheckoutService.
     */
    @PostMapping("/pago")
    public String processPayment(@Valid @ModelAttribute("paymentForm") PaymentForm paymentForm,
                                 BindingResult result,
                                 Authentication authentication,
                                 HttpSession session,
                                 Model model) {
        User user = resolveAuthenticatedUser(authentication);
        model.addAttribute("user", user);

        if (user == null) {
            model.addAttribute("error", "No se pudo identificar al usuario autenticado.");
            return "pago";
        }

        if (result.hasErrors()) {
            model.addAttribute("error", "Por favor corrige los errores en el formulario antes de continuar.");
            return "pago";
        }

        List<CartItemRequest> cartItems;
        try {
            cartItems = extractCartItems(paymentForm, session);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            log.warn("Rejected checkout with invalid cart payload for user {}", user.getEmail());
            model.addAttribute("error", "Los datos del carrito tienen un formato inválido.");
            return "pago";
        }

        try {
            Order savedOrder = checkoutService.processCheckout(user, paymentForm, cartItems);
            session.removeAttribute("carrito");
            return "redirect:/confirmacion?transactionId=" + savedOrder.getTransactionId();
        } catch (CheckoutValidationException e) {
            model.addAttribute("error", e.getMessage());
            return "pago";
        } catch (RuntimeException e) {
            log.error("Unexpected error while persisting sandbox order for user {}", user.getEmail(), e);
            model.addAttribute("error", "No fue posible procesar el pedido en este momento. Intenta nuevamente.");
            return "pago";
        }
    }

    /**
     * Displays the confirmation page only to the order owner or an administrator.
     */
    @GetMapping("/confirmacion")
    public String showConfirmation(@RequestParam String transactionId,
                                   Authentication authentication,
                                   Model model) {
        if (transactionId == null || transactionId.isBlank()) {
            return "redirect:/producto?error=orden_no_encontrada";
        }

        Order order;
        try {
            order = orderRepository.findByTransactionId(transactionId.trim());
        } catch (RuntimeException e) {
            log.error("Error loading order for confirmation view", e);
            return "redirect:/producto?error=orden_no_encontrada";
        }

        if (order == null) {
            return "redirect:/producto?error=orden_no_encontrada";
        }

        boolean isOwner = authentication != null
                && authentication.getName() != null
                && order.getUser() != null
                && order.getUser().getEmail() != null
                && order.getUser().getEmail().equalsIgnoreCase(authentication.getName());
        boolean isAdmin = authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ADMIN".equals(authority.getAuthority()));

        if (!isOwner && !isAdmin) {
            throw new AccessDeniedException("No tiene permiso para ver esta orden");
        }

        BigDecimal subtotal = calculateSubtotal(order.getOrderItems());
        BigDecimal total = order.getTotalAmount() != null
                ? order.getTotalAmount().setScale(2, RoundingMode.HALF_UP)
                : subtotal.add(CheckoutService.SHIPPING_COST).setScale(2, RoundingMode.HALF_UP);
        BigDecimal shippingCost = total.subtract(subtotal).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        model.addAttribute("order", order);
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("shippingCost", shippingCost);
        return "confirmacion";
    }

    private BigDecimal calculateSubtotal(List<OrderItem> items) {
        if (items == null || items.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return items.stream()
                .filter(item -> item != null && item.getPrice() != null && item.getQuantity() != null)
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private User resolveAuthenticatedUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return null;
        }
        String email = authentication.getName().trim();
        User user = userRepository.findByEmailIgnoreCase(email);
        if (user == null) {
            user = userRepository.findByEmail(email);
        }
        return user;
    }

    private List<CartItemRequest> extractCartItems(PaymentForm paymentForm, HttpSession session)
            throws JsonProcessingException {
        String carritoData = paymentForm.getCarritoData();
        if (carritoData != null && !carritoData.isBlank()) {
            return objectMapper.readValue(carritoData, CART_LIST_TYPE);
        }

        if (session == null) {
            return List.of();
        }

        Object sessionCart = session.getAttribute("carrito");
        if (sessionCart == null) {
            return List.of();
        }
        if (sessionCart instanceof String sessionJson) {
            if (sessionJson.isBlank()) {
                return List.of();
            }
            return objectMapper.readValue(sessionJson, CART_LIST_TYPE);
        }
        if (sessionCart instanceof Collection<?>) {
            return objectMapper.convertValue(sessionCart, CART_LIST_TYPE);
        }
        throw new IllegalArgumentException("Unsupported session cart payload");
    }
}
