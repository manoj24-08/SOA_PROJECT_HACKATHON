package com.quickcart.order.client;

/**
 * Request payload for updating inventory available quantity in Inventory Service.
 * Used for service-to-service stock adjustments and compensation.
 */
public class InventoryUpdateDto {

    private Integer availableQuantity;

    public InventoryUpdateDto() {
    }

    public InventoryUpdateDto(Integer availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(Integer availableQuantity) {
        this.availableQuantity = availableQuantity;
    }
}
