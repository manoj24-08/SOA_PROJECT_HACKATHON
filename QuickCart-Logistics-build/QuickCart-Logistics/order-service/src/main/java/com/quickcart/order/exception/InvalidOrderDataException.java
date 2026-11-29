package com.quickcart.order.exception;

/**
 * Exception thrown when invalid order or cart data is provided.
 */
public class InvalidOrderDataException extends RuntimeException {

    public InvalidOrderDataException(String message) {
        super(message);
    }
}
