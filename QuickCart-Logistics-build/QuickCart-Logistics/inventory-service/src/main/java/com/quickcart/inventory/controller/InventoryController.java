package com.quickcart.inventory.controller;

import com.quickcart.inventory.dto.InventoryCreateRequest;
import com.quickcart.inventory.dto.InventoryDeductRequest;
import com.quickcart.inventory.dto.InventoryResponse;
import com.quickcart.inventory.dto.InventoryUpdateRequest;
import com.quickcart.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for live Inventory and Stock Management operations.
 *
 * Authorization rules:
 * - GET: Accessible to any authenticated user (CUSTOMER or ADMIN)
 * - POST / PUT / DEDUCT: Restricted to ADMIN only
 */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /**
     * GET /api/inventory
     * Retrieves all product stock records.
     */
    @GetMapping
    public ResponseEntity<List<InventoryResponse>> getAllInventory() {
        List<InventoryResponse> inventoryList = inventoryService.getAllInventory();
        return ResponseEntity.ok(inventoryList);
    }

    /**
     * GET /api/inventory/{productId}
     * Retrieves stock record for a specific product.
     */
    @GetMapping("/{productId}")
    public ResponseEntity<InventoryResponse> getInventoryByProductId(@PathVariable("productId") Long productId) {
        InventoryResponse inventory = inventoryService.getInventoryByProductId(productId);
        return ResponseEntity.ok(inventory);
    }

    /**
     * POST /api/inventory
     * Initializes a stock record for a product (ADMIN only).
     */
    @PostMapping
    public ResponseEntity<InventoryResponse> createInventory(@Valid @RequestBody InventoryCreateRequest request) {
        InventoryResponse response = inventoryService.createInventory(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * PUT /api/inventory/{productId}
     * Updates live stock quantity for a product (ADMIN only).
     */
    @PutMapping("/{productId}")
    public ResponseEntity<InventoryResponse> updateInventory(
            @PathVariable("productId") Long productId,
            @Valid @RequestBody InventoryUpdateRequest request
    ) {
        InventoryResponse response = inventoryService.updateInventory(productId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/inventory/{productId}/deduct
     * Safely deducts stock for order fulfillment (ADMIN only in Review 1).
     */
    @PostMapping("/{productId}/deduct")
    public ResponseEntity<InventoryResponse> deductInventory(
            @PathVariable("productId") Long productId,
            @Valid @RequestBody InventoryDeductRequest request
    ) {
        InventoryResponse response = inventoryService.deductInventory(productId, request);
        return ResponseEntity.ok(response);
    }
}
