package com.proyectoUltimo.Proyecto.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyectoUltimo.Proyecto.dto.CartItemRequest;
import com.proyectoUltimo.Proyecto.model.Address;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderItem;
import com.proyectoUltimo.Proyecto.model.PaymentForm;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.AddressRepository;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Controller managing the academic sandbox checkout flow and order confirmation.
 * Validates cart items, product pricing, and inventory strictly server-side,
 * and enforces order ownership on confirmation views.
 */
@Controller
public class ProductsPagoController {

    private static final Logger log = LoggerFactory.getLogger(ProductsPagoController.class);
    private static final TypeReference<List<CartItemRequest>> CART_LIST_TYPE = new TypeReference<>() {};

    private static final String METHOD_SANDBOX_CARD = "SIMULADO_TARJETA";
    private static final String METHOD_SANDBOX_PSE = "SIMULADO_PSE";
    private static final String METHOD_CASH_ON_DELIVERY = "CONTRA_ENTREGA";

    private static final String STATUS_SANDBOX_PAID = "SIMULADO_PAGADO";
    private static final String STATUS_PENDING_DELIVERY = "PENDIENTE_ENTREGA";

    private final ProductsRepository productRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final AddressRepository addressRepository;
    private final ObjectMapper objectMapper;

    public ProductsPagoController(ProductsRepository productRepository,
                                  UserRepository userRepository,
                                  OrderRepository orderRepository,
                                  AddressRepository addressRepository,
                                  ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.addressRepository = addressRepository;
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
     * Validates shipping details, simulated payment method, cart items, catalog
     * pricing, and available stock before creating the order and deducting inventory.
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

        if (cartItems == null || cartItems.isEmpty()) {
            model.addAttribute("error", "No hay productos en el carrito.");
            return "pago";
        }

        Map<Integer, Integer> consolidatedQuantities = new LinkedHashMap<>();
        for (CartItemRequest item : cartItems) {
            if (item == null || item.getId() == null || item.getId() <= 0
                    || item.getCantidad() == null || item.getCantidad() < 1) {
                model.addAttribute("error",
                        "Cada producto del carrito debe tener un identificador válido y una cantidad mayor a cero.");
                return "pago";
            }

            long mergedQty = (long) consolidatedQuantities.getOrDefault(item.getId(), 0) + item.getCantidad();
            if (mergedQty > Integer.MAX_VALUE) {
                model.addAttribute("error", "La cantidad solicitada supera el límite permitido.");
                return "pago";
            }
            consolidatedQuantities.put(item.getId(), (int) mergedQty);
        }

        List<ValidatedCartLine> validatedLines = new ArrayList<>();
        double totalAmount = 0.0;

        for (Map.Entry<Integer, Integer> entry : consolidatedQuantities.entrySet()) {
            Integer productId = entry.getKey();
            int requestedQty = entry.getValue();

            Product product = productRepository.findById(productId).orElse(null);
            if (product == null) {
                model.addAttribute("error", "Uno de los productos del carrito ya no existe en el catálogo.");
                return "pago";
            }

            if (product.getPrice() <= 0 || !Double.isFinite(product.getPrice())) {
                model.addAttribute("error",
                        "El producto \"" + product.getName() + "\" no tiene un precio válido para la compra.");
                return "pago";
            }

            if (product.getQuantity() == null || product.getQuantity() < requestedQty) {
                int available = product.getQuantity() == null ? 0 : Math.max(0, product.getQuantity());
                model.addAttribute("error",
                        "Stock insuficiente para \"" + product.getName() + "\". Disponible: " + available + ".");
                return "pago";
            }

            totalAmount += product.getPrice() * requestedQty;
            validatedLines.add(new ValidatedCartLine(product, requestedQty));
        }

        if (validatedLines.isEmpty() || totalAmount <= 0 || !Double.isFinite(totalAmount)) {
            model.addAttribute("error", "El total del pedido debe ser mayor a cero.");
            return "pago";
        }

        try {
            Address address = buildShippingAddress(paymentForm, user);
            Address savedAddress = addressRepository.save(address);
            Address effectiveAddress = savedAddress != null ? savedAddress : address;

            Order order = buildOrder(user, effectiveAddress, paymentForm.getPaymentMethod());
            List<OrderItem> orderItems = new ArrayList<>();

            for (ValidatedCartLine line : validatedLines) {
                Product product = line.product();
                int qty = line.requestedQuantity();

                OrderItem orderItem = new OrderItem();
                orderItem.setOrder(order);
                orderItem.setProduct(product);
                orderItem.setQuantity(qty);
                orderItem.setPrice(product.getPrice());
                orderItems.add(orderItem);

                product.setQuantity(product.getQuantity() - qty);
                productRepository.save(product);
            }

            order.setTotalAmount(totalAmount);
            order.setOrderItems(orderItems);
            Order savedOrder = orderRepository.save(order);
            String transactionId = (savedOrder != null && savedOrder.getTransactionId() != null)
                    ? savedOrder.getTransactionId()
                    : order.getTransactionId();

            session.removeAttribute("carrito");

            return "redirect:/confirmacion?transactionId=" + transactionId;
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

        model.addAttribute("order", order);
        return "confirmacion";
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

    private Address buildShippingAddress(PaymentForm paymentForm, User user) {
        Address address = new Address();
        address.setUser(user);
        address.setStreet(paymentForm.getAddress().trim());
        address.setCity(paymentForm.getCity().trim());
        address.setState(paymentForm.getState().trim());
        address.setCountry(paymentForm.getCountry().trim());
        address.setPostalCode(paymentForm.getPostalCode().trim());
        address.setIsDefault(paymentForm.isSaveInfo());
        return address;
    }

    private Order buildOrder(User user, Address address, String paymentMethodCode) {
        Order order = new Order();
        order.setUser(user);
        order.setOrderDate(new Date());
        order.setStatus(METHOD_CASH_ON_DELIVERY.equals(paymentMethodCode)
                ? STATUS_PENDING_DELIVERY
                : STATUS_SANDBOX_PAID);
        order.setShippingAddress(address);
        order.setPaymentMethod(mapPaymentMethodLabel(paymentMethodCode));
        order.setTransactionId(UUID.randomUUID().toString());
        return order;
    }

    private String mapPaymentMethodLabel(String paymentMethodCode) {
        return switch (paymentMethodCode) {
            case METHOD_SANDBOX_CARD -> "Simulación Sandbox (Tarjeta)";
            case METHOD_SANDBOX_PSE -> "Simulación Sandbox (PSE)";
            case METHOD_CASH_ON_DELIVERY -> "Contra entrega";
            default -> throw new IllegalArgumentException("Método de pago no permitido");
        };
    }

    private record ValidatedCartLine(Product product, int requestedQuantity) {
    }
}
