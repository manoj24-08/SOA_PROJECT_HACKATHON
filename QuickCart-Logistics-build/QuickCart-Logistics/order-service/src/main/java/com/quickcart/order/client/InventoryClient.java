package com.quickcart.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * OpenFeign REST client for Inventory Service communication.
 */
@FeignClient(name = "inventory-service", configuration = FeignClientConfig.class)
public interface InventoryClient {

    @GetMapping("/api/inventory/{productId}")
    InventoryDto getInventoryByProductId(@PathVariable("productId") Long productId);

    @PostMapping("/api/inventory/{productId}/deduct")
    InventoryDto deductInventory(@PathVariable("productId") Long productId, @RequestBody InventoryDeductDto request);

    @PutMapping("/api/inventory/{productId}")
    InventoryDto updateInventory(@PathVariable("productId") Long productId, @RequestBody InventoryUpdateDto request);
}

