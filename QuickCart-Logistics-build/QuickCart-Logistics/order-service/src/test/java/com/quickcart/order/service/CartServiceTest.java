package com.quickcart.order.service;

import com.quickcart.order.client.ProductClient;
import com.quickcart.order.client.ProductDto;
import com.quickcart.order.dto.CartItemRequest;
import com.quickcart.order.dto.CartItemUpdateRequest;
import com.quickcart.order.dto.CartResponse;
import com.quickcart.order.entity.Cart;
import com.quickcart.order.entity.CartItem;
import com.quickcart.order.exception.InvalidOrderDataException;
import com.quickcart.order.exception.ResourceNotFoundException;
import com.quickcart.order.repository.CartItemRepository;
import com.quickcart.order.repository.CartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Order Service - CartService Layer Unit Tests")
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductClient productClient;

    @InjectMocks
    private CartService cartService;

    private Cart testCart;
    private ProductDto appleDto;
    private ProductDto milkDto;

    @BeforeEach
    void setUp() {
        testCart = new Cart(1L, 101L, LocalDateTime.now(), LocalDateTime.now(), null);
        appleDto = new ProductDto(1L, "Organic Apples", "Produce", new BigDecimal("4.99"));
        milkDto = new ProductDto(2L, "Whole Milk", "Dairy", new BigDecimal("3.49"));
    }

    @Test
    @DisplayName("Should retrieve customer cart or create a new one if not exists")
    void testGetCustomerCartCreatesNew() {
        when(cartRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenReturn(testCart);

        CartResponse response = cartService.getCustomerCart(101L);

        assertNotNull(response);
        assertEquals(101L, response.getUserId());
        assertEquals(BigDecimal.ZERO, response.getTotalAmount());
        assertTrue(response.getItems().isEmpty());
    }

    @Test
    @DisplayName("Should add new item to cart and calculate correct subtotal and total")
    void testAddItemToCartSuccess() {
        when(productClient.getProductById(1L)).thenReturn(appleDto);
        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(testCart));
        when(cartRepository.save(any(Cart.class))).thenReturn(testCart);

        CartItemRequest request = new CartItemRequest(1L, 2);
        CartResponse response = cartService.addItemToCart(101L, request);

        assertNotNull(response);
        assertEquals(1, response.getItems().size());
        assertEquals("Organic Apples", response.getItems().get(0).getProductName());
        assertEquals(2, response.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("4.99"), response.getItems().get(0).getUnitPrice());
        assertEquals(new BigDecimal("9.98"), response.getItems().get(0).getSubtotal());
        assertEquals(new BigDecimal("9.98"), response.getTotalAmount());
    }

    @Test
    @DisplayName("Should increment quantity when adding existing product to cart")
    void testAddExistingItemIncrementsQuantity() {
        CartItem existingItem = new CartItem(1L, testCart, 1L, 2);
        testCart.addItem(existingItem);

        when(productClient.getProductById(1L)).thenReturn(appleDto);
        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(testCart));
        when(cartRepository.save(any(Cart.class))).thenReturn(testCart);

        CartItemRequest request = new CartItemRequest(1L, 3);
        CartResponse response = cartService.addItemToCart(101L, request);

        assertNotNull(response);
        assertEquals(1, response.getItems().size());
        assertEquals(5, response.getItems().get(0).getQuantity()); // 2 + 3 = 5
        assertEquals(new BigDecimal("24.95"), response.getTotalAmount()); // 5 * 4.99 = 24.95
    }

    @Test
    @DisplayName("Should update quantity of an item in cart successfully")
    void testUpdateCartItemSuccess() {
        CartItem existingItem = new CartItem(1L, testCart, 1L, 2);
        testCart.addItem(existingItem);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(testCart));
        when(cartRepository.save(any(Cart.class))).thenReturn(testCart);
        when(productClient.getProductById(1L)).thenReturn(appleDto);

        CartItemUpdateRequest updateRequest = new CartItemUpdateRequest(4);
        CartResponse response = cartService.updateCartItem(101L, 1L, updateRequest);

        assertNotNull(response);
        assertEquals(4, response.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("19.96"), response.getTotalAmount());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when updating item not in cart")
    void testUpdateCartItemNotFound() {
        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(testCart));

        CartItemUpdateRequest updateRequest = new CartItemUpdateRequest(2);
        assertThrows(ResourceNotFoundException.class, () -> cartService.updateCartItem(101L, 999L, updateRequest));
    }

    @Test
    @DisplayName("Should remove item from cart successfully")
    void testRemoveCartItemSuccess() {
        CartItem item1 = new CartItem(1L, testCart, 1L, 2);
        testCart.addItem(item1);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(testCart));
        when(cartRepository.save(any(Cart.class))).thenReturn(testCart);

        CartResponse response = cartService.removeCartItem(101L, 1L);

        assertNotNull(response);
        assertTrue(response.getItems().isEmpty());
        assertEquals(BigDecimal.ZERO, response.getTotalAmount());
    }

    @Test
    @DisplayName("Should clear all items from cart")
    void testClearCartSuccess() {
        CartItem item1 = new CartItem(1L, testCart, 1L, 2);
        CartItem item2 = new CartItem(2L, testCart, 2L, 1);
        testCart.addItem(item1);
        testCart.addItem(item2);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(testCart));
        when(cartRepository.save(any(Cart.class))).thenReturn(testCart);

        CartResponse response = cartService.clearCart(101L);

        assertNotNull(response);
        assertTrue(response.getItems().isEmpty());
    }

    @Test
    @DisplayName("Should throw InvalidOrderDataException when adding item with invalid quantity")
    void testAddItemInvalidQuantity() {
        CartItemRequest zeroQty = new CartItemRequest(1L, 0);
        assertThrows(InvalidOrderDataException.class, () -> cartService.addItemToCart(101L, zeroQty));

        CartItemRequest negativeQty = new CartItemRequest(1L, -3);
        assertThrows(InvalidOrderDataException.class, () -> cartService.addItemToCart(101L, negativeQty));
    }
}
