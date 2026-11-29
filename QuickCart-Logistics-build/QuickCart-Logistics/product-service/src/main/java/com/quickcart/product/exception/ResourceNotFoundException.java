package com.quickcart.product.exception;

/**
 * Exception thrown when a requested product cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
