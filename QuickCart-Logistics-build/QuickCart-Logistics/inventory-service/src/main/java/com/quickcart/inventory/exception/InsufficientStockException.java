package com.quickcart.inventory.exception;

/**
 * Business exception thrown when requested stock deduction exceeds available quantity.
 */
public class InsufficientStockException extends RuntimeException {

    private final Long productId;
    private final Integer availableQuantity;
    private final Integer requestedQuantity;

    public InsufficientStockException(Long productId, Integer availableQuantity, Integer requestedQuantity) {
        super(String.format("Insufficient stock for product ID %d: requested %d, but only %d available",
                productId, requestedQuantity, availableQuantity));
        this.productId = productId;
        this.availableQuantity = availableQuantity;
        this.requestedQuantity = requestedQuantity;
    }

    public Long getProductId() {
        return productId;
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public Integer getRequestedQuantity() {
        return requestedQuantity;
    }
}
