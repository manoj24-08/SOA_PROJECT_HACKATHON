package com.quickcart.inventory.service;

import com.quickcart.inventory.dto.InventoryCreateRequest;
import com.quickcart.inventory.dto.InventoryDeductRequest;
import com.quickcart.inventory.dto.InventoryResponse;
import com.quickcart.inventory.dto.InventoryUpdateRequest;
import com.quickcart.inventory.entity.Inventory;
import com.quickcart.inventory.exception.DuplicateResourceException;
import com.quickcart.inventory.exception.InsufficientStockException;
import com.quickcart.inventory.exception.InvalidInventoryDataException;
import com.quickcart.inventory.exception.ResourceNotFoundException;
import com.quickcart.inventory.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Inventory Service - Service Layer Unit Tests")
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @InjectMocks
    private InventoryService inventoryService;

    private Inventory inventory1;
    private Inventory inventory2;

    @BeforeEach
    void setUp() {
        inventory1 = new Inventory(1L, 50, LocalDateTime.now());
        inventory2 = new Inventory(2L, 100, LocalDateTime.now());
    }

    @Test
    @DisplayName("Should successfully create initial inventory record")
    void testCreateInventorySuccess() {
        InventoryCreateRequest request = new InventoryCreateRequest(3L, 25);
        when(inventoryRepository.existsById(3L)).thenReturn(false);
        when(inventoryRepository.save(any(Inventory.class))).thenReturn(new Inventory(3L, 25, LocalDateTime.now()));

        InventoryResponse response = inventoryService.createInventory(request);

        assertNotNull(response);
        assertEquals(3L, response.getProductId());
        assertEquals(25, response.getAvailableQuantity());
        verify(inventoryRepository, times(1)).save(any(Inventory.class));
    }

    @Test
    @DisplayName("Should throw DuplicateResourceException when creating existing product inventory")
    void testCreateInventoryDuplicate() {
        InventoryCreateRequest request = new InventoryCreateRequest(1L, 25);
        when(inventoryRepository.existsById(1L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> inventoryService.createInventory(request));
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    @Test
    @DisplayName("Should throw InvalidInventoryDataException when creating inventory with negative quantity")
    void testCreateInventoryNegativeQuantity() {
        InventoryCreateRequest request = new InventoryCreateRequest(3L, -5);
        assertThrows(InvalidInventoryDataException.class, () -> inventoryService.createInventory(request));
    }

    @Test
    @DisplayName("Should retrieve inventory by productId successfully")
    void testGetInventoryByProductIdSuccess() {
        when(inventoryRepository.findById(1L)).thenReturn(Optional.of(inventory1));

        InventoryResponse response = inventoryService.getInventoryByProductId(1L);

        assertNotNull(response);
        assertEquals(1L, response.getProductId());
        assertEquals(50, response.getAvailableQuantity());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when product inventory does not exist")
    void testGetInventoryNotFound() {
        when(inventoryRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> inventoryService.getInventoryByProductId(999L));
    }

    @Test
    @DisplayName("Should retrieve all inventory records")
    void testGetAllInventory() {
        when(inventoryRepository.findAll()).thenReturn(Arrays.asList(inventory1, inventory2));

        List<InventoryResponse> responses = inventoryService.getAllInventory();

        assertEquals(2, responses.size());
        assertEquals(1L, responses.get(0).getProductId());
        assertEquals(2L, responses.get(1).getProductId());
    }

    @Test
    @DisplayName("Should successfully update inventory quantity")
    void testUpdateInventorySuccess() {
        InventoryUpdateRequest request = new InventoryUpdateRequest(75);
        when(inventoryRepository.findById(1L)).thenReturn(Optional.of(inventory1));
        when(inventoryRepository.save(any(Inventory.class))).thenReturn(inventory1);

        InventoryResponse response = inventoryService.updateInventory(1L, request);

        assertNotNull(response);
        assertEquals(75, response.getAvailableQuantity());
        verify(inventoryRepository, times(1)).save(inventory1);
    }

    @Test
    @DisplayName("Should throw InvalidInventoryDataException when updating with negative quantity")
    void testUpdateInventoryNegativeQuantity() {
        InventoryUpdateRequest request = new InventoryUpdateRequest(-10);
        assertThrows(InvalidInventoryDataException.class, () -> inventoryService.updateInventory(1L, request));
    }

    @Test
    @DisplayName("Should safely deduct valid stock quantity")
    void testDeductValidQuantitySuccess() {
        InventoryDeductRequest request = new InventoryDeductRequest(10);
        when(inventoryRepository.findById(1L)).thenReturn(Optional.of(inventory1));
        when(inventoryRepository.save(any(Inventory.class))).thenReturn(inventory1);

        InventoryResponse response = inventoryService.deductInventory(1L, request);

        assertNotNull(response);
        assertEquals(40, response.getAvailableQuantity()); // 50 - 10 = 40
        verify(inventoryRepository, times(1)).save(inventory1);
    }

    @Test
    @DisplayName("Should throw InsufficientStockException when requested deduction exceeds available stock")
    void testDeductInsufficientStock() {
        InventoryDeductRequest request = new InventoryDeductRequest(60); // current = 50
        when(inventoryRepository.findById(1L)).thenReturn(Optional.of(inventory1));

        InsufficientStockException exception = assertThrows(
                InsufficientStockException.class,
                () -> inventoryService.deductInventory(1L, request)
        );

        assertEquals(1L, exception.getProductId());
        assertEquals(50, exception.getAvailableQuantity());
        assertEquals(60, exception.getRequestedQuantity());
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    @Test
    @DisplayName("Should reject deduction when requested quantity is zero")
    void testDeductZeroQuantityRejected() {
        InventoryDeductRequest request = new InventoryDeductRequest(0);
        assertThrows(InvalidInventoryDataException.class, () -> inventoryService.deductInventory(1L, request));
    }

    @Test
    @DisplayName("Should reject deduction when requested quantity is negative")
    void testDeductNegativeQuantityRejected() {
        InventoryDeductRequest request = new InventoryDeductRequest(-5);
        assertThrows(InvalidInventoryDataException.class, () -> inventoryService.deductInventory(1L, request));
    }
}
