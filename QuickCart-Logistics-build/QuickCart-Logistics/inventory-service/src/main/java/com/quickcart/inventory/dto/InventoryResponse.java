package com.quickcart.inventory.dto;

import com.quickcart.inventory.entity.Inventory;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Standard response DTO for inventory stock status.
 */
public class InventoryResponse {

    private Long productId;
    private Integer availableQuantity;
    private LocalDateTime lastUpdated;

    public InventoryResponse() {
    }

    public InventoryResponse(Long productId, Integer availableQuantity, LocalDateTime lastUpdated) {
        this.productId = productId;
        this.availableQuantity = availableQuantity;
        this.lastUpdated = lastUpdated;
    }

    public static InventoryResponse fromEntity(Inventory inventory) {
        if (inventory == null) {
            return null;
        }
        return new InventoryResponse(
                inventory.getProductId(),
                inventory.getAvailableQuantity(),
                inventory.getLastUpdated()
        );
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InventoryResponse that = (InventoryResponse) o;
        return Objects.equals(productId, that.productId) &&
                Objects.equals(availableQuantity, that.availableQuantity);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, availableQuantity);
    }

    @Override
    public String toString() {
        return "InventoryResponse{" +
                "productId=" + productId +
                ", availableQuantity=" + availableQuantity +
                ", lastUpdated=" + lastUpdated +
                '}';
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

        public InventoryResponse build() {
            return new InventoryResponse(productId, availableQuantity, lastUpdated);
        }
    }
}
