package com.quickcart.order.controller;

import com.quickcart.order.config.UserPrincipal;
import com.quickcart.order.dto.OrderResponse;
import com.quickcart.order.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for Order creation and retrieval in QuickCart Logistics.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * POST /api/orders
     * Places an order from the authenticated customer's current cart.
     */
    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(@AuthenticationPrincipal UserPrincipal principal) {
        OrderResponse order = orderService.placeOrder(principal.getUserId());
        return new ResponseEntity<>(order, HttpStatus.CREATED);
    }

    /**
     * GET /api/orders
     * Retrieves all orders for the authenticated customer (or all orders if admin).
     */
    @GetMapping
    public ResponseEntity<List<OrderResponse>> getOrders(@AuthenticationPrincipal UserPrincipal principal) {
        List<OrderResponse> orders = orderService.getOrders(principal.getUserId(), principal.getRole());
        return ResponseEntity.ok(orders);
    }

    /**
     * GET /api/orders/{orderId}
     * Retrieves a single order by ID (with ownership validation).
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable("orderId") Long orderId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        OrderResponse order = orderService.getOrderById(orderId, principal.getUserId(), principal.getRole());
        return ResponseEntity.ok(order);
    }
}
