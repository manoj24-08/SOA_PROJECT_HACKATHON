package com.quickcart.order.exception;

/**
 * Exception thrown when a requested cart, product, or order is not found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
