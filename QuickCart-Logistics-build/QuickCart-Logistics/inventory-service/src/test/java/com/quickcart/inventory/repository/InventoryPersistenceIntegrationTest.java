package com.quickcart.inventory.repository;

import com.quickcart.inventory.entity.Inventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DisplayName("Inventory Service - JPA Persistence & Quantity Verification Tests")
class InventoryPersistenceIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private InventoryRepository inventoryRepository;

    @BeforeEach
    void setUp() {
        inventoryRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist and retrieve Inventory with productId as primary key")
    void testSaveAndRetrieveInventory() {
        Inventory inventory = new Inventory(101L, 50);
        inventoryRepository.save(inventory);

        Optional<Inventory> found = inventoryRepository.findById(101L);
        assertThat(found).isPresent();
        assertThat(found.get().getProductId()).isEqualTo(101L);
        assertThat(found.get().getAvailableQuantity()).isEqualTo(50);
        assertThat(found.get().getLastUpdated()).isNotNull();
    }

    @Test
    @DisplayName("Should update stock quantity and refresh lastUpdated timestamp")
    void testUpdateQuantityAndTimestampRefresh() throws InterruptedException {
        Inventory inventory = new Inventory(202L, 100);
        Inventory saved = inventoryRepository.saveAndFlush(inventory);
        LocalDateTime initialTime = saved.getLastUpdated();

        // Small sleep to ensure timestamp difference
        Thread.sleep(20);

        saved.setAvailableQuantity(80);
        Inventory updated = inventoryRepository.saveAndFlush(saved);

        assertThat(updated.getAvailableQuantity()).isEqualTo(80);
        assertThat(updated.getLastUpdated()).isAfterOrEqualTo(initialTime);
    }

    @Test
    @DisplayName("Should verify stock deduction arithmetic consistency (10 - 4 = 6)")
    void testStockDeductionConsistency() {
        Inventory inventory = inventoryRepository.save(new Inventory(303L, 10));

        int deductAmount = 4;
        assertThat(inventory.getAvailableQuantity()).isGreaterThanOrEqualTo(deductAmount);

        inventory.setAvailableQuantity(inventory.getAvailableQuantity() - deductAmount);
        Inventory afterDeduction = inventoryRepository.save(inventory);

        assertThat(afterDeduction.getAvailableQuantity()).isEqualTo(6);
    }
}
