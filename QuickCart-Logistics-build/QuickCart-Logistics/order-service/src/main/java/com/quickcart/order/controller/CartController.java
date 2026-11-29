package com.quickcart.order.controller;

import com.quickcart.order.config.UserPrincipal;
import com.quickcart.order.dto.CartItemRequest;
import com.quickcart.order.dto.CartItemUpdateRequest;
import com.quickcart.order.dto.CartResponse;
import com.quickcart.order.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for customer Cart operations in QuickCart Logistics.
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    /**
     * GET /api/cart
     * Retrieves the authenticated customer's shopping cart.
     */
    @GetMapping
    public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal UserPrincipal principal) {
        CartResponse cart = cartService.getCustomerCart(principal.getUserId());
        return ResponseEntity.ok(cart);
    }

    /**
     * POST /api/cart/items
     * Adds an item or increments its quantity in customer's shopping cart.
     */
    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CartItemRequest request
    ) {
        CartResponse cart = cartService.addItemToCart(principal.getUserId(), request);
        return ResponseEntity.ok(cart);
    }

    /**
     * PUT /api/cart/items/{productId}
     * Sets the quantity of an item in customer's shopping cart.
     */
    @PutMapping("/items/{productId}")
    public ResponseEntity<CartResponse> updateItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("productId") Long productId,
            @Valid @RequestBody CartItemUpdateRequest request
    ) {
        CartResponse cart = cartService.updateCartItem(principal.getUserId(), productId, request);
        return ResponseEntity.ok(cart);
    }

    /**
     * DELETE /api/cart/items/{productId}
     * Removes an item from customer's shopping cart.
     */
    @DeleteMapping("/items/{productId}")
    public ResponseEntity<CartResponse> removeItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("productId") Long productId
    ) {
        CartResponse cart = cartService.removeCartItem(principal.getUserId(), productId);
        return ResponseEntity.ok(cart);
    }

    /**
     * DELETE /api/cart
     * Clears all items from customer's shopping cart.
     */
    @DeleteMapping
    public ResponseEntity<CartResponse> clearCart(@AuthenticationPrincipal UserPrincipal principal) {
        CartResponse cart = cartService.clearCart(principal.getUserId());
        return ResponseEntity.ok(cart);
    }
}
