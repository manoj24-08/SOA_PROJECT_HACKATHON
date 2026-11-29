package com.quickcart.product.exception;

/**
 * Exception thrown when invalid product business data is provided.
 */
public class InvalidProductDataException extends RuntimeException {

    public InvalidProductDataException(String message) {
        super(message);
    }
}
