package com.quickcart.order.exception;

/**
 * Exception thrown when attempting to place an order from an empty cart.
 */
public class EmptyCartException extends RuntimeException {

    public EmptyCartException(String message) {
        super(message);
    }
}
