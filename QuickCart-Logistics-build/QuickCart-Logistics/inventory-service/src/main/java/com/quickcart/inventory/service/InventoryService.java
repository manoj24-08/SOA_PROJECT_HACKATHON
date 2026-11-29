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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Business service managing live stock and inventory quantities in QuickCart Logistics.
 *
 * ARCHITECTURAL RULE:
 * Inventory Service is the AUTHORITATIVE OWNER of live stock quantity.
 * Stock deductions are protected by transactional boundaries to guarantee data consistency
 * and prevent negative stock levels.
 */
@Service
@Transactional
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;

    public InventoryService(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    /**
     * Retrieves all inventory stock records.
     */
    @Transactional(readOnly = true)
    public List<InventoryResponse> getAllInventory() {
        return inventoryRepository.findAll().stream()
                .map(InventoryResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves live stock record for a given product ID.
     */
    @Transactional(readOnly = true)
    public InventoryResponse getInventoryByProductId(Long productId) {
        Inventory inventory = inventoryRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory for product ID " + productId + " was not found"));
        return InventoryResponse.fromEntity(inventory);
    }

    /**
     * Creates an initial stock record for a product (ADMIN only).
     */
    public InventoryResponse createInventory(InventoryCreateRequest request) {
        if (request == null || request.getProductId() == null) {
            throw new InvalidInventoryDataException("Product ID is required for inventory creation");
        }
        if (request.getAvailableQuantity() == null || request.getAvailableQuantity() < 0) {
            throw new InvalidInventoryDataException("Available quantity must be non-negative");
        }
        if (inventoryRepository.existsById(request.getProductId())) {
            throw new DuplicateResourceException("Inventory for product ID " + request.getProductId() + " already exists");
        }

        Inventory inventory = Inventory.builder()
                .productId(request.getProductId())
                .availableQuantity(request.getAvailableQuantity())
                .lastUpdated(LocalDateTime.now())
                .build();

        Inventory saved = inventoryRepository.save(inventory);
        log.info("Initialized inventory for product ID: {} with quantity: {}", saved.getProductId(), saved.getAvailableQuantity());
        return InventoryResponse.fromEntity(saved);
    }

    /**
     * Updates available stock quantity for a product (ADMIN only).
     */
    public InventoryResponse updateInventory(Long productId, InventoryUpdateRequest request) {
        if (request == null || request.getAvailableQuantity() == null || request.getAvailableQuantity() < 0) {
            throw new InvalidInventoryDataException("Available quantity must be non-negative");
        }

        Inventory inventory = inventoryRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory for product ID " + productId + " was not found"));

        inventory.setAvailableQuantity(request.getAvailableQuantity());
        inventory.setLastUpdated(LocalDateTime.now());

        Inventory updated = inventoryRepository.save(inventory);
        log.info("Updated inventory for product ID: {} to new quantity: {}", productId, updated.getAvailableQuantity());
        return InventoryResponse.fromEntity(updated);
    }

    /**
     * Safely deducts stock for order fulfillment.
     * Enforces consistency and rejects deductions that would produce negative stock.
     */
    public InventoryResponse deductInventory(Long productId, InventoryDeductRequest request) {
        if (request == null || request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new InvalidInventoryDataException("Deduction quantity must be strictly greater than 0");
        }

        Inventory inventory = inventoryRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory for product ID " + productId + " was not found"));

        int currentStock = inventory.getAvailableQuantity();
        int deductAmount = request.getQuantity();

        if (currentStock < deductAmount) {
            log.warn("Stock deduction rejected for product ID {}: requested {}, available {}", productId, deductAmount, currentStock);
            throw new InsufficientStockException(productId, currentStock, deductAmount);
        }

        int newStock = currentStock - deductAmount;
        inventory.setAvailableQuantity(newStock);
        inventory.setLastUpdated(LocalDateTime.now());

        Inventory saved = inventoryRepository.save(inventory);
        log.info("Successfully deducted {} units for product ID: {}. Remaining stock: {}", deductAmount, productId, newStock);
        return InventoryResponse.fromEntity(saved);
    }
}
