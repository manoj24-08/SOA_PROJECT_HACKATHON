package com.quickcart.order.service;

import com.quickcart.order.client.InventoryClient;
import com.quickcart.order.client.InventoryDeductDto;
import com.quickcart.order.client.InventoryDto;
import com.quickcart.order.client.ProductClient;
import com.quickcart.order.client.ProductDto;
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
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Order Service - OrderService Layer Unit Tests")
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductClient productClient;

    @Mock
    private InventoryClient inventoryClient;

    @InjectMocks
    private OrderService orderService;

    private Cart customerCart;
    private ProductDto avocadoDto;
    private ProductDto milkDto;

    @BeforeEach
    void setUp() {
        customerCart = new Cart(1L, 101L, LocalDateTime.now(), LocalDateTime.now(), null);
        avocadoDto = new ProductDto(1L, "Organic Hass Avocado", "Produce", new BigDecimal("2.49"));
        milkDto = new ProductDto(2L, "Whole Milk 1 Gallon", "Dairy", new BigDecimal("3.49"));
    }

    @Test
    @DisplayName("Should successfully place order, deduct stock, confirm order, and clear cart")
    void testPlaceOrderSuccess() {
        CartItem item1 = new CartItem(1L, customerCart, 1L, 2);
        CartItem item2 = new CartItem(2L, customerCart, 2L, 1);
        customerCart.addItem(item1);
        customerCart.addItem(item2);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));
        when(productClient.getProductById(1L)).thenReturn(avocadoDto);
        when(productClient.getProductById(2L)).thenReturn(milkDto);
        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class))).thenReturn(new InventoryDto(1L, 48, LocalDateTime.now()));
        when(inventoryClient.deductInventory(eq(2L), any(InventoryDeductDto.class))).thenReturn(new InventoryDto(2L, 99, LocalDateTime.now()));

        Order savedOrder = Order.builder()
                .orderId(501L)
                .userId(101L)
                .totalAmount(new BigDecimal("8.47")) // (2 * 2.49) + (1 * 3.49) = 4.98 + 3.49 = 8.47
                .orderStatus(OrderStatus.CONFIRMED)
                .createdAt(LocalDateTime.now())
                .build();
        savedOrder.addItem(new OrderItem(1L, savedOrder, 1L, 2, new BigDecimal("2.49"), new BigDecimal("4.98")));
        savedOrder.addItem(new OrderItem(2L, savedOrder, 2L, 1, new BigDecimal("3.49"), new BigDecimal("3.49")));

        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        OrderResponse response = orderService.placeOrder(101L);

        assertNotNull(response);
        assertEquals(501L, response.getOrderId());
        assertEquals(OrderStatus.CONFIRMED, response.getOrderStatus());
        assertEquals(new BigDecimal("8.47"), response.getTotalAmount());
        assertEquals(2, response.getItems().size());
        assertTrue(customerCart.getItems().isEmpty()); // Cart must be cleared

        verify(inventoryClient, times(1)).deductInventory(eq(1L), any(InventoryDeductDto.class));
        verify(inventoryClient, times(1)).deductInventory(eq(2L), any(InventoryDeductDto.class));
        verify(cartRepository, times(1)).save(customerCart);
    }

    @Test
    @DisplayName("Should throw EmptyCartException when attempting to place order from empty cart")
    void testPlaceOrderEmptyCart() {
        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));

        assertThrows(EmptyCartException.class, () -> orderService.placeOrder(101L));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    @DisplayName("Should throw InsufficientStockException and not confirm order when stock is insufficient")
    void testPlaceOrderInsufficientStock() {
        CartItem item1 = new CartItem(1L, customerCart, 1L, 100);
        customerCart.addItem(item1);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));
        when(productClient.getProductById(1L)).thenReturn(avocadoDto);

        Request dummyRequest = Request.create(Request.HttpMethod.POST, "/api/inventory/1/deduct", Collections.emptyMap(), null, null, null);
        FeignException.Conflict conflictException = new FeignException.Conflict("Insufficient stock", dummyRequest, null, Collections.emptyMap());

        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class))).thenThrow(conflictException);

        assertThrows(InsufficientStockException.class, () -> orderService.placeOrder(101L));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    @DisplayName("Should throw DownstreamServiceException when Product Service is unavailable")
    void testPlaceOrderProductServiceUnavailable() {
        CartItem item1 = new CartItem(1L, customerCart, 1L, 2);
        customerCart.addItem(item1);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));

        Request dummyRequest = Request.create(Request.HttpMethod.GET, "/api/products/1", Collections.emptyMap(), null, null, null);
        FeignException.BadGateway badGateway = new FeignException.BadGateway("Downstream unavailable", dummyRequest, null, Collections.emptyMap());

        when(productClient.getProductById(1L)).thenThrow(badGateway);

        assertThrows(DownstreamServiceException.class, () -> orderService.placeOrder(101L));
        verify(inventoryClient, never()).deductInventory(anyLong(), any());
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    @DisplayName("Should retrieve only authenticated customer's orders")
    void testGetCustomerOrders() {
        Order o1 = new Order(1L, 101L, new BigDecimal("15.00"), OrderStatus.CONFIRMED, LocalDateTime.now(), Collections.emptyList());
        when(orderRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(o1));

        List<OrderResponse> orders = orderService.getOrders(101L, "ROLE_CUSTOMER");

        assertEquals(1, orders.size());
        assertEquals(101L, orders.get(0).getUserId());
    }

    @Test
    @DisplayName("Should allow admin to view all orders")
    void testGetAdminOrders() {
        Order o1 = new Order(1L, 101L, new BigDecimal("15.00"), OrderStatus.CONFIRMED, LocalDateTime.now(), Collections.emptyList());
        Order o2 = new Order(2L, 102L, new BigDecimal("25.00"), OrderStatus.CONFIRMED, LocalDateTime.now(), Collections.emptyList());
        when(orderRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(o1, o2));

        List<OrderResponse> orders = orderService.getOrders(999L, "ROLE_ADMIN");

        assertEquals(2, orders.size());
    }

    @Test
    @DisplayName("Should throw UnauthorizedAccessException when customer attempts to view another customer's order")
    void testGetOrderUnauthorizedCustomerAccess() {
        Order o1 = new Order(1L, 101L, new BigDecimal("15.00"), OrderStatus.CONFIRMED, LocalDateTime.now(), Collections.emptyList());
        when(orderRepository.findById(1L)).thenReturn(Optional.of(o1));

        assertThrows(UnauthorizedAccessException.class, () -> orderService.getOrderById(1L, 102L, "ROLE_CUSTOMER"));
    }

    @Test
    @DisplayName("Should allow admin to view any customer's order")
    void testGetOrderAdminAllowed() {
        Order o1 = new Order(1L, 101L, new BigDecimal("15.00"), OrderStatus.CONFIRMED, LocalDateTime.now(), Collections.emptyList());
        when(orderRepository.findById(1L)).thenReturn(Optional.of(o1));

        OrderResponse response = orderService.getOrderById(1L, 999L, "ROLE_ADMIN");

        assertNotNull(response);
        assertEquals(1L, response.getOrderId());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when order does not exist")
    void testGetOrderNotFound() {
        when(orderRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.getOrderById(999L, 101L, "ROLE_CUSTOMER"));
    }

    @Test
    @DisplayName("Should trigger compensation and preserve cart when order persistence fails after successful inventory deduction")
    void testPlaceOrderInventoryDeductionSucceedsButOrderPersistenceFails_TriggersCompensationAndPreservesCart() {
        CartItem item1 = new CartItem(1L, customerCart, 1L, 2);
        customerCart.addItem(item1);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));
        when(productClient.getProductById(1L)).thenReturn(avocadoDto);
        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class)))
                .thenReturn(new InventoryDto(1L, 18, LocalDateTime.now()));

        // Simulate database persistence failure after inventory deduction
        when(orderRepository.save(any(Order.class)))
                .thenThrow(new RuntimeException("Database error during order persistence"));

        // Setup mock for compensation
        when(inventoryClient.getInventoryByProductId(1L))
                .thenReturn(new InventoryDto(1L, 18, LocalDateTime.now()));

        assertThrows(DownstreamServiceException.class, () -> orderService.placeOrder(101L));

        // Verify compensation called to restore 18 + 2 = 20
        verify(inventoryClient, times(1)).updateInventory(eq(1L), any());
        // Verify cart is NOT cleared
        assertEquals(1, customerCart.getItems().size());
        verify(cartRepository, never()).save(customerCart);
    }

    @Test
    @DisplayName("Should compensate previously deducted items when subsequent item deduction fails")
    void testPlaceOrderMultiItemDeductionFailsPartway_CompensatesFirstItemAndPreservesCart() {
        CartItem item1 = new CartItem(1L, customerCart, 1L, 2);
        CartItem item2 = new CartItem(2L, customerCart, 2L, 5);
        customerCart.addItem(item1);
        customerCart.addItem(item2);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));
        when(productClient.getProductById(1L)).thenReturn(avocadoDto);
        when(productClient.getProductById(2L)).thenReturn(milkDto);

        // Item 1 deduction succeeds
        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class)))
                .thenReturn(new InventoryDto(1L, 18, LocalDateTime.now()));

        // Item 2 deduction fails with 409 Conflict (Insufficient Stock)
        Request dummyRequest = Request.create(Request.HttpMethod.POST, "/api/inventory/2/deduct", Collections.emptyMap(), null, null, null);
        FeignException.Conflict conflictException = new FeignException.Conflict("Insufficient stock", dummyRequest, null, Collections.emptyMap());
        when(inventoryClient.deductInventory(eq(2L), any(InventoryDeductDto.class))).thenThrow(conflictException);

        // Compensation mock for Item 1
        when(inventoryClient.getInventoryByProductId(1L))
                .thenReturn(new InventoryDto(1L, 18, LocalDateTime.now()));

        assertThrows(InsufficientStockException.class, () -> orderService.placeOrder(101L));

        // Verify compensation was triggered for Item 1 (restoring 2 units)
        verify(inventoryClient, times(1)).updateInventory(eq(1L), any());
        // Verify no order was saved
        verify(orderRepository, never()).save(any(Order.class));
        // Verify cart is preserved
        assertEquals(2, customerCart.getItems().size());
    }

    @Test
    @DisplayName("Should handle compensation failure gracefully without returning confirmed order")
    void testPlaceOrderCompensationFails_LogsCriticalErrorAndDoesNotReturnConfirmedOrder() {
        CartItem item1 = new CartItem(1L, customerCart, 1L, 2);
        customerCart.addItem(item1);

        when(cartRepository.findByUserId(101L)).thenReturn(Optional.of(customerCart));
        when(productClient.getProductById(1L)).thenReturn(avocadoDto);
        when(inventoryClient.deductInventory(eq(1L), any(InventoryDeductDto.class)))
                .thenReturn(new InventoryDto(1L, 18, LocalDateTime.now()));

        when(orderRepository.save(any(Order.class)))
                .thenThrow(new RuntimeException("Order persistence crash"));

        // Simulate compensation failure in Inventory Service
        when(inventoryClient.getInventoryByProductId(1L))
                .thenThrow(new RuntimeException("Inventory Service network timeout during compensation"));

        assertThrows(DownstreamServiceException.class, () -> orderService.placeOrder(101L));

        // Cart is preserved
        assertEquals(1, customerCart.getItems().size());
        verify(cartRepository, never()).save(customerCart);
    }
}

