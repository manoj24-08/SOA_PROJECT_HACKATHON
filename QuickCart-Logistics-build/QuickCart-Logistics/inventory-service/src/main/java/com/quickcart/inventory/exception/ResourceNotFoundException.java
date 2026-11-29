package com.quickcart.inventory.exception;

/**
 * Exception thrown when inventory for a given product ID is not found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
