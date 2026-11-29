package com.quickcart.order.client;

import java.time.LocalDateTime;

/**
 * Inventory metadata DTO retrieved from Inventory Service via Feign.
 */
public class InventoryDto {

    private Long productId;
    private Integer availableQuantity;
    private LocalDateTime lastUpdated;

    public InventoryDto() {
    }

    public InventoryDto(Long productId, Integer availableQuantity, LocalDateTime lastUpdated) {
        this.productId = productId;
        this.availableQuantity = availableQuantity;
        this.lastUpdated = lastUpdated;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(Integer availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public static class Builder {
        private Long productId;
        private Integer availableQuantity;
        private LocalDateTime lastUpdated;

        public Builder productId(Long productId) {
            this.productId = productId;
            return this;
        }

        public Builder availableQuantity(Integer availableQuantity) {
            this.availableQuantity = availableQuantity;
            return this;
        }

        public Builder lastUpdated(LocalDateTime lastUpdated) {
            this.lastUpdated = lastUpdated;
            return this;
        }

        public InventoryDto build() {
            return new InventoryDto(productId, availableQuantity, lastUpdated);
        }
    }
}
