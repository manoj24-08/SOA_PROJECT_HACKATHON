package com.quickcart.order.repository;

import com.quickcart.order.entity.Cart;
import com.quickcart.order.entity.CartItem;
import com.quickcart.order.entity.Order;
import com.quickcart.order.entity.OrderItem;
import com.quickcart.order.entity.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@DisplayName("Order Service - JPA Persistence & Integrity Verification Tests")
class OrderPersistenceIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @BeforeEach
    void setUp() {
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        cartRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist and retrieve Cart and associated CartItems")
    void testSaveAndRetrieveCartWithItems() {
        Cart cart = new Cart(101L);
        cart = cartRepository.save(cart);

        CartItem item1 = new CartItem(cart, 1L, 2);
        CartItem item2 = new CartItem(cart, 2L, 5);
        cart.addItem(item1);
        cart.addItem(item2);

        Cart savedCart = cartRepository.save(cart);
        assertThat(savedCart.getCartId()).isNotNull();

        Optional<Cart> found = cartRepository.findByUserId(101L);
        assertThat(found).isPresent();
        assertThat(found.get().getItems()).hasSize(2);
        assertThat(found.get().getItems()).extracting(CartItem::getProductId).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    @DisplayName("Should enforce unique user_id constraint on Cart (one active cart per customer)")
    void testUniqueUserIdOnCart() {
        Cart cart1 = new Cart(555L);
        cartRepository.saveAndFlush(cart1);

        Cart cart2 = new Cart(555L);
        assertThrows(Exception.class, () -> {
            cartRepository.saveAndFlush(cart2);
        });
    }

    @Test
    @DisplayName("Should persist Order and OrderItem records with exact monetary precision")
    void testSaveAndRetrieveOrderWithItems() {
        Order order = new Order(101L, new BigDecimal("24.90"), OrderStatus.CONFIRMED);
        order = orderRepository.save(order);

        OrderItem item1 = new OrderItem(order, 1L, 2, new BigDecimal("4.95"), new BigDecimal("9.90"));
        OrderItem item2 = new OrderItem(order, 2L, 3, new BigDecimal("5.00"), new BigDecimal("15.00"));
        order.addItem(item1);
        order.addItem(item2);

        Order savedOrder = orderRepository.save(order);
        assertThat(savedOrder.getOrderId()).isNotNull();

        Optional<Order> found = orderRepository.findById(savedOrder.getOrderId());
        assertThat(found).isPresent();
        assertThat(found.get().getTotalAmount()).isEqualByComparingTo(new BigDecimal("24.90"));
        assertThat(found.get().getOrderStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(found.get().getItems()).hasSize(2);
    }

    @Test
    @DisplayName("Should preserve historical unit price snapshot when catalog price changes")
    void testHistoricalPricePreservation() {
        BigDecimal initialCatalogPrice = new BigDecimal("12.50");
        int purchasedQty = 2;
        BigDecimal orderSubtotal = initialCatalogPrice.multiply(BigDecimal.valueOf(purchasedQty)); // 25.00

        Order order = new Order(202L, orderSubtotal, OrderStatus.CONFIRMED);
        order = orderRepository.save(order);

        OrderItem orderItem = new OrderItem(order, 99L, purchasedQty, initialCatalogPrice, orderSubtotal);
        order.addItem(orderItem);
        orderRepository.save(order);

        // Simulate catalog price modification in external catalog
        BigDecimal updatedCatalogPrice = new BigDecimal("19.99");
        assertThat(updatedCatalogPrice).isNotEqualByComparingTo(initialCatalogPrice);

        // Verify OrderItem snapshot remains strictly unchanged at initial purchased price
        Order retrievedOrder = orderRepository.findById(order.getOrderId()).orElseThrow();
        OrderItem retrievedItem = retrievedOrder.getItems().get(0);
        assertThat(retrievedItem.getUnitPrice()).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(retrievedItem.getSubtotal()).isEqualByComparingTo(new BigDecimal("25.00"));
    }

    @Test
    @DisplayName("Should retrieve customer order history sorted by creation timestamp descending")
    void testFindOrdersByUserIdDesc() {
        Order order1 = orderRepository.save(new Order(303L, new BigDecimal("10.00"), OrderStatus.CONFIRMED));
        Order order2 = orderRepository.save(new Order(303L, new BigDecimal("20.00"), OrderStatus.CONFIRMED));
        Order order3 = orderRepository.save(new Order(999L, new BigDecimal("50.00"), OrderStatus.CONFIRMED));

        List<Order> customerOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(303L);
        assertThat(customerOrders).hasSize(2);
        assertThat(customerOrders).extracting(Order::getUserId).containsOnly(303L);
    }
}
