package com.quickcart.product.exception;

/**
 * Exception thrown when a JWT token is invalid or expired.
 */
public class InvalidJwtException extends RuntimeException {

    public InvalidJwtException(String message) {
        super(message);
    }
}
