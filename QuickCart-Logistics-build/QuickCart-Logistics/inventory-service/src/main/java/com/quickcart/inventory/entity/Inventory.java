package com.quickcart.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Inventory JPA Entity representing live stock levels for grocery items in QuickCart Logistics.
 *
 * ARCHITECTURAL RULE:
 * Inventory Service is the AUTHORITATIVE OWNER of live inventory/stock quantity.
 * Product Service owns catalog metadata only (name, category, price).
 * Live stock state is never duplicated across service boundaries.
 */
@Entity
@Table(name = "inventory")
public class Inventory {

    @Id
    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @Column(name = "available_quantity", nullable = false)
    private Integer availableQuantity;

    @Column(name = "last_updated", nullable = false)
    private LocalDateTime lastUpdated;

    public Inventory() {
    }

    public Inventory(Long productId, Integer availableQuantity) {
        this.productId = productId;
        this.availableQuantity = availableQuantity;
        this.lastUpdated = LocalDateTime.now();
    }

    public Inventory(Long productId, Integer availableQuantity, LocalDateTime lastUpdated) {
        this.productId = productId;
        this.availableQuantity = availableQuantity;
        this.lastUpdated = lastUpdated != null ? lastUpdated : LocalDateTime.now();
    }

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        this.lastUpdated = LocalDateTime.now();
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
        this.lastUpdated = LocalDateTime.now();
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
        Inventory inventory = (Inventory) o;
        return Objects.equals(productId, inventory.productId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId);
    }

    @Override
    public String toString() {
        return "Inventory{" +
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

        public Inventory build() {
            return new Inventory(productId, availableQuantity, lastUpdated);
        }
    }
}
