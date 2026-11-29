package com.quickcart.order.exception;

/**
 * Exception thrown when a user attempts to access another user's cart or order.
 */
public class UnauthorizedAccessException extends RuntimeException {

    public UnauthorizedAccessException(String message) {
        super(message);
    }
}
