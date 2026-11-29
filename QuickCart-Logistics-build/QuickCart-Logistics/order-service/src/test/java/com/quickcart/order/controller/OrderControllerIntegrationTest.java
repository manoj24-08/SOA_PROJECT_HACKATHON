package com.quickcart.order.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickcart.order.client.InventoryClient;
import com.quickcart.order.client.InventoryDeductDto;
import com.quickcart.order.client.InventoryDto;
import com.quickcart.order.client.ProductClient;
import com.quickcart.order.client.ProductDto;
import com.quickcart.order.config.JwtUtil;
import com.quickcart.order.dto.CartItemRequest;
import com.quickcart.order.dto.CartItemUpdateRequest;
import com.quickcart.order.entity.Cart;
import com.quickcart.order.entity.CartItem;
import com.quickcart.order.entity.Order;
import com.quickcart.order.entity.OrderStatus;
import com.quickcart.order.repository.CartRepository;
import com.quickcart.order.repository.OrderRepository;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Order Service - Controller & Security Integration Tests")
class OrderControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProductClient productClient;

    @MockBean
    private InventoryClient inventoryClient;

    private String customerToken;
    private String otherCustomerToken;
    private String adminToken;
    private ProductDto sampleProduct;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        cartRepository.deleteAll();

        customerToken = "Bearer " + jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");
        otherCustomerToken = "Bearer " + jwtUtil.generateToken(102L, "other@quickcart.com", "ROLE_CUSTOMER");
        adminToken = "Bearer " + jwtUtil.generateToken(999L, "admin@quickcart.com", "ROLE_ADMIN");

        sampleProduct = new ProductDto(1L, "Organic Hass Avocado", "Produce", new BigDecimal("2.49"));
    }

    @Test
    @DisplayName("GET /api/cart with valid CUSTOMER JWT should return customer's cart")
    void testGetCartWithCustomerToken() throws Exception {
        mockMvc.perform(get("/api/cart")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(101)))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalAmount", is(0)));
    }

    @Test
    @DisplayName("POST /api/cart/items should add product to cart and calculate correct total")
    void testAddItemToCart() throws Exception {
        when(productClient.getProductById(1L)).thenReturn(sampleProduct);

        CartItemRequest request = new CartItemRequest(1L, 3);

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productId", is(1)))
                .andExpect(jsonPath("$.items[0].quantity", is(3)))
                .andExpect(jsonPath("$.items[0].unitPrice", is(2.49)))
                .andExpect(jsonPath("$.items[0].subtotal", is(7.47)))
                .andExpect(jsonPath("$.totalAmount", is(7.47)));
    }

    @Test
    @DisplayName("PUT /api/cart/items/{productId} should update item quantity in cart")
    void testUpdateCartItemQuantity() throws Exception {
        when(productClient.getProductById(1L)).thenReturn(sampleProduct);

        // First add item
        Cart cart = new Cart(101L);
        cart.addItem(new CartItem(cart, 1L, 2));
        cartRepository.save(cart);

        CartItemUpdateRequest updateRequest = new CartItemUpdateRequest(5);

        mockMvc.perform(put("/api/cart/items/1")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity", is(5)))
                .andExpect(jsonPath("$.totalAmount", is(12.45)));
    }

    @Test
    @DisplayName("DELETE /api/cart/items/{productId} should remove specific item from cart")
    void testRemoveItemFromCart() throws Exception {
        Cart cart = new Cart(101L);
        cart.addItem(new CartItem(cart, 1L, 2));
        cartRepository.save(cart);

        mockMvc.perform(delete("/api/cart/items/1")
                        .header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalAmount", is(0)));
    }

    @Test
    @DisplayName("DELETE /api/cart should clear all items in customer cart")
    void testClearCart() throws Exception {
        Cart cart = new Cart(101L);
        cart.addItem(new CartItem(cart, 1L, 2));
        cartRepository.save(cart);

        mockMvc.perform(delete("/api/cart")
                        .header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    @DisplayName("POST /api/orders should place order, deduct inventory, confirm order, and clear cart")
    void testPlaceOrderSuccess() throws Exception {
        when(productClient.getProductById(1L)).thenReturn(sampleProduct);
        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class)))
                .thenReturn(new InventoryDto(1L, 48, LocalDateTime.now()));

        Cart cart = new Cart(101L);
        cart.addItem(new CartItem(cart, 1L, 2));
        cartRepository.save(cart);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId", notNullValue()))
                .andExpect(jsonPath("$.userId", is(101)))
                .andExpect(jsonPath("$.orderStatus", is("CONFIRMED")))
                .andExpect(jsonPath("$.totalAmount", is(4.98)))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productId", is(1)))
                .andExpect(jsonPath("$.items[0].quantity", is(2)))
                .andExpect(jsonPath("$.items[0].unitPrice", is(2.49)))
                .andExpect(jsonPath("$.items[0].subtotal", is(4.98)));

        // Verify cart is now empty
        mockMvc.perform(get("/api/cart")
                        .header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    @DisplayName("POST /api/orders with insufficient stock should return 409 Conflict and not create confirmed order")
    void testPlaceOrderInsufficientStockConflict() throws Exception {
        when(productClient.getProductById(1L)).thenReturn(sampleProduct);

        Request dummyRequest = Request.create(Request.HttpMethod.POST, "/api/inventory/1/deduct", Collections.emptyMap(), null, null, null);
        FeignException.Conflict conflictException = new FeignException.Conflict("Insufficient stock", dummyRequest, null, Collections.emptyMap());

        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class))).thenThrow(conflictException);

        Cart cart = new Cart(101L);
        cart.addItem(new CartItem(cart, 1L, 50));
        cartRepository.save(cart);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.error", is("Conflict")));

        // Verify order repository is still empty
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("GET /api/orders/{orderId} should prevent customer from viewing another customer's order")
    void testGetOrderOtherCustomerForbidden() throws Exception {
        Order otherOrder = orderRepository.save(new Order(102L, new BigDecimal("25.00"), OrderStatus.CONFIRMED));

        mockMvc.perform(get("/api/orders/" + otherOrder.getOrderId())
                        .header("Authorization", customerToken) // Customer 101 attempting to view Customer 102's order
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @DisplayName("GET /api/orders/{orderId} allows ADMIN to view any customer's order")
    void testGetOrderAdminAllowed() throws Exception {
        Order customerOrder = orderRepository.save(new Order(101L, new BigDecimal("25.00"), OrderStatus.CONFIRMED));

        mockMvc.perform(get("/api/orders/" + customerOrder.getOrderId())
                        .header("Authorization", adminToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId", is(customerOrder.getOrderId().intValue())))
                .andExpect(jsonPath("$.userId", is(101)));
    }

    @Test
    @DisplayName("Requests without JWT should return 401 Unauthorized")
    void testUnauthenticatedRequest() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("Requests with invalid JWT should return 401 Unauthorized")
    void testInvalidTokenRequest() throws Exception {
        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer invalid.fake.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("Verify service-to-service internal system token is never exposed in API response")
    void testServiceToServiceTokenNotExposedInApiResponse() throws Exception {
        when(productClient.getProductById(1L)).thenReturn(sampleProduct);
        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class)))
                .thenReturn(new InventoryDto(1L, 48, LocalDateTime.now()));

        Cart cart = new Cart(101L);
        cart.addItem(new CartItem(cart, 1L, 2));
        cartRepository.save(cart);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.*", not(hasItem("system:order-service"))))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.serviceToken").doesNotExist())
                .andExpect(content().string(not(containsString("system:order-service"))))
                .andExpect(content().string(not(containsString("QuickCartLogisticsSecretKey"))));
    }
}

