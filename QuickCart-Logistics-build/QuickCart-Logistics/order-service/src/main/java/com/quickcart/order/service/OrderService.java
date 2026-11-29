package com.quickcart.order.service;

import com.quickcart.order.client.InventoryClient;
import com.quickcart.order.client.InventoryDeductDto;
import com.quickcart.order.client.InventoryDto;
import com.quickcart.order.client.InventoryUpdateDto;
import com.quickcart.order.client.ProductClient;
import com.quickcart.order.client.ProductDto;
import com.quickcart.order.dto.OrderItemResponse;
import com.quickcart.order.dto.OrderResponse;
import com.quickcart.order.entity.Cart;
import com.quickcart.order.entity.CartItem;
import com.quickcart.order.entity.Order;
import com.quickcart.order.entity.OrderItem;
import com.quickcart.order.entity.OrderStatus;
import com.quickcart.order.exception.DownstreamServiceException;
import com.quickcart.order.exception.EmptyCartException;
import com.quickcart.order.exception.InsufficientStockException;
import com.quickcart.order.exception.ResourceNotFoundException;
import com.quickcart.order.exception.UnauthorizedAccessException;
import com.quickcart.order.repository.CartRepository;
import com.quickcart.order.repository.OrderRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Service managing order placement and lifecycle workflows in QuickCart Logistics.
 *
 * ARCHITECTURAL CLARIFICATION:
 * This workflow is consistency-aware and failure-safe across microservice boundaries.
 * No distributed 2PC is claimed. Orders are marked CONFIRMED only after successful
 * live stock deduction from the authoritative Inventory Service.
 */
@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;

    public OrderService(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            ProductClient productClient,
            InventoryClient inventoryClient
    ) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productClient = productClient;
        this.inventoryClient = inventoryClient;
    }

    /**
     * Places an order from the customer's active shopping cart.
     *
     * CONSISTENCY-AWARE WORKFLOW WITH BEST-EFFORT COMPENSATION:
     * 1. Validates non-empty customer cart.
     * 2. Retrieves current authoritative pricing and catalog metadata from Product Service.
     * 3. Calculates line item subtotals and overall order total using BigDecimal.
     * 4. Deducts stock line-by-line from Inventory Service via service-to-service calls.
     * 5. Persists Order (CONFIRMED) and OrderItem records (locking historical snapshot unitPrice).
     * 6. Clears customer cart ONLY after successful order persistence.
     *
     * In the event of any failure during stock deduction or order persistence:
     * - Best-effort compensation reverses any stock already deducted in Inventory Service.
     * - The local order transaction rolls back.
     * - The customer cart is PRESERVED.
     * - No CONFIRMED order is ever returned.
     * - If compensation fails, critical logs are emitted for operator intervention.
     */
    public OrderResponse placeOrder(Long userId) {
        // 1. Fetch customer cart
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EmptyCartException("Cannot place order: Cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException("Cannot place order: Cart is empty");
        }

        log.info("Initiating order placement for user ID {} with {} items", userId, cart.getItems().size());

        // 2. Fetch catalog metadata and calculate item totals
        Map<Long, ProductDto> productCache = new HashMap<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem item : cart.getItems()) {
            ProductDto product = fetchProduct(item.getProductId());
            productCache.put(item.getProductId(), product);

            BigDecimal unitPrice = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
            totalAmount = totalAmount.add(subtotal);
        }

        // Track items for which stock was successfully deducted to enable compensation if later steps fail
        List<CartItem> deductedItems = new ArrayList<>();

        try {
            // 3. Perform live stock deductions via Inventory Service
            for (CartItem item : cart.getItems()) {
                deductInventoryStock(item.getProductId(), item.getQuantity());
                deductedItems.add(item);
            }

            // 4. Create and persist confirmed order
            Order order = Order.builder()
                    .userId(userId)
                    .totalAmount(totalAmount)
                    .orderStatus(OrderStatus.CONFIRMED)
                    .createdAt(LocalDateTime.now())
                    .build();

            for (CartItem item : cart.getItems()) {
                ProductDto product = productCache.get(item.getProductId());
                BigDecimal unitPrice = product.getPrice();
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));

                OrderItem orderItem = OrderItem.builder()
                        .order(order)
                        .productId(item.getProductId())
                        .quantity(item.getQuantity())
                        .unitPrice(unitPrice)
                        .subtotal(subtotal)
                        .build();

                order.addItem(orderItem);
            }

            Order savedOrder = orderRepository.save(order);
            log.info("Order placed successfully with ID: {} and status: {}", savedOrder.getOrderId(), savedOrder.getOrderStatus());

            // 5. Clear customer cart only after successful order persistence
            cart.clearItems();
            cartRepository.save(cart);

            return buildOrderResponse(savedOrder, productCache);

        } catch (Exception e) {
            log.error("Order placement failed for user ID {}: {}. Triggering consistency compensation for {} deducted items.",
                    userId, e.getMessage(), deductedItems.size());

            // Execute best-effort compensation for all items already deducted
            compensateDeductedInventory(deductedItems);

            // Re-throw domain exceptions or wrap unexpected errors
            if (e instanceof InsufficientStockException || e instanceof EmptyCartException ||
                    e instanceof ResourceNotFoundException || e instanceof DownstreamServiceException) {
                throw e;
            }
            throw new DownstreamServiceException("Order placement failed during persistence: " + e.getMessage(), e);
        }
    }

    /**
     * Executes best-effort compensation to restore deducted inventory stock.
     */
    private void compensateDeductedInventory(List<CartItem> deductedItems) {
        if (deductedItems == null || deductedItems.isEmpty()) {
            return;
        }

        for (CartItem item : deductedItems) {
            try {
                log.info("Executing stock compensation for product ID: {}, restoring quantity: {}",
                        item.getProductId(), item.getQuantity());
                InventoryDto current = inventoryClient.getInventoryByProductId(item.getProductId());
                if (current != null && current.getAvailableQuantity() != null) {
                    int restoredQuantity = current.getAvailableQuantity() + item.getQuantity();
                    inventoryClient.updateInventory(item.getProductId(), new InventoryUpdateDto(restoredQuantity));
                    log.info("Successfully compensated stock for product ID: {}. Restored to: {}",
                            item.getProductId(), restoredQuantity);
                }
            } catch (Exception compEx) {
                log.error("CRITICAL CONSISTENCY ALERT: Failed to compensate stock for product ID: {} (quantity: {}). Downstream error: {}",
                        item.getProductId(), item.getQuantity(), compEx.getMessage());
            }
        }
    }


    /**
     * Retrieves orders list filtered by role (customers see only own orders; admins see all).
     */
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(Long userId, String role) {
        List<Order> orders;
        if (isAdmin(role)) {
            orders = orderRepository.findAllByOrderByCreatedAtDesc();
        } else {
            orders = orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
        }

        return orders.stream()
                .map(this::buildOrderResponse)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves single order by ID with ownership authorization check.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId, Long userId, String role) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order with ID " + orderId + " was not found"));

        if (!isAdmin(role) && !Objects.equals(order.getUserId(), userId)) {
            throw new UnauthorizedAccessException("Access denied: You do not have permission to view this order");
        }

        return buildOrderResponse(order);
    }

    private ProductDto fetchProduct(Long productId) {
        try {
            ProductDto product = productClient.getProductById(productId);
            if (product == null || product.getPrice() == null) {
                throw new ResourceNotFoundException("Product with ID " + productId + " was not found in catalog");
            }
            return product;
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Product with ID " + productId + " was not found in catalog");
        } catch (FeignException e) {
            log.error("Downstream Product Service error for product ID {}: {}", productId, e.getMessage());
            throw new DownstreamServiceException("Product Service is currently unavailable to verify product details", e);
        }
    }

    private void deductInventoryStock(Long productId, Integer quantity) {
        try {
            inventoryClient.deductInventory(productId, new InventoryDeductDto(quantity));
        } catch (FeignException e) {
            if (e.status() == 409) {
                log.warn("Inventory deduction rejected for product ID {}: Insufficient stock", productId);
                throw new InsufficientStockException(productId, "Insufficient stock in Inventory Service for product ID " + productId);
            }
            log.error("Downstream Inventory Service error for product ID {}: status={}, message={}",
                    productId, e.status(), e.getMessage());
            throw new DownstreamServiceException("Inventory Service is currently unavailable to deduct stock", e);
        }
    }

    private boolean isAdmin(String role) {
        return role != null && (role.contains("ADMIN") || role.equalsIgnoreCase("ROLE_ADMIN"));
    }

    private OrderResponse buildOrderResponse(Order order) {
        return buildOrderResponse(order, new HashMap<>());
    }

    private OrderResponse buildOrderResponse(Order order, Map<Long, ProductDto> productCache) {
        List<OrderItemResponse> itemResponses = new ArrayList<>();

        for (OrderItem item : order.getItems()) {
            ProductDto product = productCache.get(item.getProductId());
            if (product == null) {
                try {
                    product = productClient.getProductById(item.getProductId());
                } catch (Exception e) {
                    product = new ProductDto(item.getProductId(), "Product #" + item.getProductId(), "General", item.getUnitPrice());
                }
            }

            String productName = product != null && product.getName() != null ? product.getName() : "Product #" + item.getProductId();

            itemResponses.add(OrderItemResponse.builder()
                    .orderItemId(item.getOrderItemId())
                    .productId(item.getProductId())
                    .productName(productName)
                    .quantity(item.getQuantity())
                    .unitPrice(item.getUnitPrice())
                    .subtotal(item.getSubtotal())
                    .build());
        }

        return OrderResponse.builder()
                .orderId(order.getOrderId())
                .userId(order.getUserId())
                .totalAmount(order.getTotalAmount())
                .orderStatus(order.getOrderStatus())
                .items(itemResponses)
                .createdAt(order.getCreatedAt())
                .build();
    }
}
