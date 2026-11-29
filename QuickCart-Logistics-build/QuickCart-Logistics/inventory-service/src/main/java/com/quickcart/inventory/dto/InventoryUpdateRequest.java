package com.quickcart.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating stock quantity of a product.
 */
public class InventoryUpdateRequest {

    @NotNull(message = "Available quantity is required")
    @Min(value = 0, message = "Available quantity must be non-negative")
    private Integer availableQuantity;

    public InventoryUpdateRequest() {
    }

    public InventoryUpdateRequest(Integer availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(Integer availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public static class Builder {
        private Integer availableQuantity;

        public Builder availableQuantity(Integer availableQuantity) {
            this.availableQuantity = availableQuantity;
            return this;
        }

        public InventoryUpdateRequest build() {
            return new InventoryUpdateRequest(availableQuantity);
        }
    }
}
