package com.quickcart.inventory.exception;

/**
 * Exception thrown when invalid inventory data (e.g., negative or zero deduction quantities) is provided.
 */
public class InvalidInventoryDataException extends RuntimeException {

    public InvalidInventoryDataException(String message) {
        super(message);
    }
}
