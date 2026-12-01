package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.CartItemRequest;
import com.proyectoUltimo.Proyecto.model.Address;
import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderItem;
import com.proyectoUltimo.Proyecto.model.OrderStatus;
import com.proyectoUltimo.Proyecto.model.PaymentForm;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.AddressRepository;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Transactional checkout implementation enforcing deterministic lock ordering,
 * atomic stock decrement, BigDecimal pricing, and canonical shipping cost.
 */
@Service
public class CheckoutServiceImpl implements CheckoutService {

    private static final String METHOD_SANDBOX_CARD = "SIMULADO_TARJETA";
    private static final String METHOD_SANDBOX_PSE = "SIMULADO_PSE";
    private static final String METHOD_CASH_ON_DELIVERY = "CONTRA_ENTREGA";

    private static final OrderStatus STATUS_SANDBOX_PAID = OrderStatus.SIMULADO_PAGADO;
    private static final OrderStatus STATUS_PENDING_DELIVERY = OrderStatus.PENDIENTE_ENTREGA;

    private final ProductsRepository productRepository;
    private final OrderRepository orderRepository;
    private final AddressRepository addressRepository;

    public CheckoutServiceImpl(ProductsRepository productRepository,
                               OrderRepository orderRepository,
                               AddressRepository addressRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.addressRepository = addressRepository;
    }

    @Override
    @Transactional
    public Order processCheckout(User user, PaymentForm paymentForm, List<CartItemRequest> cartItems) {
        if (user == null) {
            throw new CheckoutValidationException("No se pudo identificar al usuario autenticado.");
        }
        if (cartItems == null || cartItems.isEmpty()) {
            throw new CheckoutValidationException("No hay productos en el carrito.");
        }

        // TreeMap guarantees deterministic productId ASC ordering to prevent concurrent deadlocks.
        Map<Integer, Integer> consolidatedQuantities = new TreeMap<>();
        for (CartItemRequest item : cartItems) {
            if (item == null || item.getId() == null || item.getId() <= 0
                    || item.getCantidad() == null || item.getCantidad() < 1) {
                throw new CheckoutValidationException(
                        "Cada producto del carrito debe tener un identificador válido y una cantidad mayor a cero.");
            }

            long mergedQty = (long) consolidatedQuantities.getOrDefault(item.getId(), 0) + item.getCantidad();
            if (mergedQty > Integer.MAX_VALUE) {
                throw new CheckoutValidationException("La cantidad solicitada supera el límite permitido.");
            }
            consolidatedQuantities.put(item.getId(), (int) mergedQty);
        }

        List<ValidatedCartLine> validatedLines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (Map.Entry<Integer, Integer> entry : consolidatedQuantities.entrySet()) {
            Integer productId = entry.getKey();
            int requestedQty = entry.getValue();

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new CheckoutValidationException(
                            "Uno de los productos del carrito ya no existe en el catálogo."));

            BigDecimal unitPrice = product.getPrice();
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new CheckoutValidationException(
                        "El producto \"" + product.getName() + "\" no tiene un precio válido para la compra.");
            }

            Integer currentStock = product.getQuantity();
            if (currentStock == null || currentStock < requestedQty) {
                int available = currentStock == null ? 0 : Math.max(0, currentStock);
                throw new CheckoutValidationException(
                        "Stock insuficiente para \"" + product.getName() + "\". Disponible: " + available + ".");
            }

            BigDecimal normalizedPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(normalizedPrice.multiply(BigDecimal.valueOf(requestedQty)));
            validatedLines.add(new ValidatedCartLine(product, normalizedPrice, requestedQty));
        }

        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        if (validatedLines.isEmpty() || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CheckoutValidationException("El total del pedido debe ser mayor a cero.");
        }

        // Execute atomic stock decrements BEFORE persisting Address/Order so clearAutomatically=true
        // never detaches newly persisted entities in the current transaction.
        for (ValidatedCartLine line : validatedLines) {
            int updatedRows = productRepository.decrementStockIfAvailable(line.product().getId(), line.requestedQuantity());
            if (updatedRows == 0) {
                throw new CheckoutValidationException(
                        "Stock insuficiente para \"" + line.product().getName()
                                + "\" debido a compras concurrentes. Intenta nuevamente.");
            }
        }

        BigDecimal totalAmount = subtotal.add(SHIPPING_COST).setScale(2, RoundingMode.HALF_UP);

        Address address = buildShippingAddress(paymentForm, user);
        Address savedAddress = addressRepository.save(address);
        Address effectiveAddress = savedAddress != null ? savedAddress : address;

        Order order = buildOrder(user, effectiveAddress, paymentForm.getPaymentMethod());
        List<OrderItem> orderItems = new ArrayList<>();

        for (ValidatedCartLine line : validatedLines) {
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(line.product());
            orderItem.setQuantity(line.requestedQuantity());
            orderItem.setPrice(line.unitPrice());
            orderItems.add(orderItem);
        }

        order.setTotalAmount(totalAmount);
        order.setOrderItems(orderItems);
        Order savedOrder = orderRepository.save(order);
        return savedOrder != null ? savedOrder : order;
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
        order.setOrderDate(LocalDateTime.now());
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
            default -> throw new CheckoutValidationException("Método de pago no permitido");
        };
    }

    private record ValidatedCartLine(Product product, BigDecimal unitPrice, int requestedQuantity) {
    }
}
