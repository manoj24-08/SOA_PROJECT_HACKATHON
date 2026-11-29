package com.quickcart.order.exception;

/**
 * Business exception thrown when order placement fails due to insufficient stock in Inventory Service.
 */
public class InsufficientStockException extends RuntimeException {

    private final Long productId;

    public InsufficientStockException(Long productId, String message) {
        super(message);
        this.productId = productId;
    }

    public Long getProductId() {
        return productId;
    }
}
