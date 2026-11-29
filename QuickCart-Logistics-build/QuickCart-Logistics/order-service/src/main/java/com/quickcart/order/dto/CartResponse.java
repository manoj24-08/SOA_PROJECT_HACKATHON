package com.quickcart.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cart response representation returned to authenticated customers.
 */
public class CartResponse {

    private Long cartId;
    private Long userId;
    private List<CartItemResponse> items = new ArrayList<>();
    private BigDecimal totalAmount;
    private LocalDateTime updatedAt;

    public CartResponse() {
        this.totalAmount = BigDecimal.ZERO;
    }

    public CartResponse(Long cartId, Long userId, List<CartItemResponse> items, BigDecimal totalAmount, LocalDateTime updatedAt) {
        this.cartId = cartId;
        this.userId = userId;
        this.items = items != null ? items : new ArrayList<>();
        this.totalAmount = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        this.updatedAt = updatedAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getCartId() {
        return cartId;
    }

    public void setCartId(Long cartId) {
        this.cartId = cartId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public List<CartItemResponse> getItems() {
        return items;
    }

    public void setItems(List<CartItemResponse> items) {
        this.items = items;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public static class Builder {
        private Long cartId;
        private Long userId;
        private List<CartItemResponse> items = new ArrayList<>();
        private BigDecimal totalAmount = BigDecimal.ZERO;
        private LocalDateTime updatedAt;

        public Builder cartId(Long cartId) {
            this.cartId = cartId;
            return this;
        }

        public Builder userId(Long userId) {
            this.userId = userId;
            return this;
        }

        public Builder items(List<CartItemResponse> items) {
            this.items = items;
            return this;
        }

        public Builder totalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public Builder updatedAt(LocalDateTime updatedAt) {
            this.updatedAt = updatedAt;
            return this;
        }

        public CartResponse build() {
            return new CartResponse(cartId, userId, items, totalAmount, updatedAt);
        }
    }
}
