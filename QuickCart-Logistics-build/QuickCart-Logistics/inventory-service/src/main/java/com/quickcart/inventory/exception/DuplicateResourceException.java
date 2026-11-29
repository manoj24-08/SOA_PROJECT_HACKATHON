package com.quickcart.inventory.exception;

/**
 * Exception thrown when an inventory record already exists for a given product ID.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
