package com.quickcart.order.service;

import com.quickcart.order.client.ProductClient;
import com.quickcart.order.client.ProductDto;
import com.quickcart.order.dto.CartItemRequest;
import com.quickcart.order.dto.CartItemResponse;
import com.quickcart.order.dto.CartItemUpdateRequest;
import com.quickcart.order.dto.CartResponse;
import com.quickcart.order.entity.Cart;
import com.quickcart.order.entity.CartItem;
import com.quickcart.order.exception.DownstreamServiceException;
import com.quickcart.order.exception.InvalidOrderDataException;
import com.quickcart.order.exception.ResourceNotFoundException;
import com.quickcart.order.repository.CartItemRepository;
import com.quickcart.order.repository.CartRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service managing customer cart operations in QuickCart Logistics.
 */
@Service
@Transactional
public class CartService {

    private static final Logger log = LoggerFactory.getLogger(CartService.class);

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductClient productClient;

    public CartService(CartRepository cartRepository, CartItemRepository cartItemRepository, ProductClient productClient) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productClient = productClient;
    }

    /**
     * Gets existing customer cart or creates a new empty cart.
     */
    public Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Cart newCart = new Cart(userId);
                    return cartRepository.save(newCart);
                });
    }

    /**
     * Retrieves customer cart with populated product details and calculations.
     */
    @Transactional(readOnly = true)
    public CartResponse getCustomerCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return buildCartResponse(cart);
    }

    /**
     * Adds an item to the customer's cart. If item already exists, quantity is incremented.
     */
    public CartResponse addItemToCart(Long userId, CartItemRequest request) {
        if (request == null || request.getProductId() == null || request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new InvalidOrderDataException("Valid product ID and positive quantity are required");
        }

        // Validate product exists in Product Service
        verifyProductExists(request.getProductId());

        Cart cart = getOrCreateCart(userId);
        Optional<CartItem> existingItemOpt = cart.findItemByProductId(request.getProductId());

        if (existingItemOpt.isPresent()) {
            CartItem existingItem = existingItemOpt.get();
            existingItem.setQuantity(existingItem.getQuantity() + request.getQuantity());
            log.info("Incremented quantity for product ID: {} in user {}'s cart to {}",
                    request.getProductId(), userId, existingItem.getQuantity());
        } else {
            CartItem newItem = CartItem.builder()
                    .cart(cart)
                    .productId(request.getProductId())
                    .quantity(request.getQuantity())
                    .build();
            cart.addItem(newItem);
            log.info("Added new product ID: {} (qty: {}) to user {}'s cart",
                    request.getProductId(), request.getQuantity(), userId);
        }

        Cart savedCart = cartRepository.save(cart);
        return buildCartResponse(savedCart);
    }

    /**
     * Updates quantity of a specific item in customer's cart.
     */
    public CartResponse updateCartItem(Long userId, Long productId, CartItemUpdateRequest request) {
        if (request == null || request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new InvalidOrderDataException("Quantity must be strictly positive");
        }

        Cart cart = getOrCreateCart(userId);
        CartItem cartItem = cart.findItemByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product ID " + productId + " is not in your cart"));

        cartItem.setQuantity(request.getQuantity());
        cart.setUpdatedAt(LocalDateTime.now());

        Cart savedCart = cartRepository.save(cart);
        log.info("Updated product ID: {} quantity to {} in user {}'s cart", productId, request.getQuantity(), userId);
        return buildCartResponse(savedCart);
    }

    /**
     * Removes an item from the customer's cart.
     */
    public CartResponse removeCartItem(Long userId, Long productId) {
        Cart cart = getOrCreateCart(userId);
        CartItem cartItem = cart.findItemByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product ID " + productId + " is not in your cart"));

        cart.removeItem(cartItem);
        Cart savedCart = cartRepository.save(cart);
        log.info("Removed product ID: {} from user {}'s cart", productId, userId);
        return buildCartResponse(savedCart);
    }

    /**
     * Clears all items from the customer's cart.
     */
    public CartResponse clearCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        cart.clearItems();
        Cart savedCart = cartRepository.save(cart);
        log.info("Cleared all items from user {}'s cart", userId);
        return buildCartResponse(savedCart);
    }

    private ProductDto verifyProductExists(Long productId) {
        try {
            ProductDto product = productClient.getProductById(productId);
            if (product == null) {
                throw new ResourceNotFoundException("Product with ID " + productId + " was not found in catalog");
            }
            return product;
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Product with ID " + productId + " was not found in catalog");
        } catch (FeignException e) {
            log.error("Product Service communication error for product {}: {}", productId, e.getMessage());
            throw new DownstreamServiceException("Product Service is currently unavailable", e);
        }
    }

    private CartResponse buildCartResponse(Cart cart) {
        List<CartItemResponse> itemResponses = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem item : cart.getItems()) {
            ProductDto product;
            try {
                product = productClient.getProductById(item.getProductId());
            } catch (Exception e) {
                log.warn("Failed to fetch product details for product ID {}: {}", item.getProductId(), e.getMessage());
                product = new ProductDto(item.getProductId(), "Product #" + item.getProductId(), "General", BigDecimal.ZERO);
            }

            BigDecimal unitPrice = product != null && product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
            totalAmount = totalAmount.add(subtotal);

            itemResponses.add(CartItemResponse.builder()
                    .productId(item.getProductId())
                    .productName(product != null ? product.getName() : "Product #" + item.getProductId())
                    .quantity(item.getQuantity())
                    .unitPrice(unitPrice)
                    .subtotal(subtotal)
                    .build());
        }

        return CartResponse.builder()
                .cartId(cart.getCartId())
                .userId(cart.getUserId())
                .items(itemResponses)
                .totalAmount(totalAmount)
                .updatedAt(cart.getUpdatedAt())
                .build();
    }
}
