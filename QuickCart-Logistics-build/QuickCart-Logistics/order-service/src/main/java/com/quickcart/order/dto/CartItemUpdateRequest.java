package com.quickcart.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating the quantity of an item in customer's cart.
 */
public class CartItemUpdateRequest {

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    public CartItemUpdateRequest() {
    }

    public CartItemUpdateRequest(Integer quantity) {
        this.quantity = quantity;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public static class Builder {
        private Integer quantity;

        public Builder quantity(Integer quantity) {
            this.quantity = quantity;
            return this;
        }

        public CartItemUpdateRequest build() {
            return new CartItemUpdateRequest(quantity);
        }
    }
}
