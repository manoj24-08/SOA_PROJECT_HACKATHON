package com.quickcart.order.exception;

/**
 * Exception thrown when a downstream microservice call (Product Service or Inventory Service) fails.
 */
public class DownstreamServiceException extends RuntimeException {

    public DownstreamServiceException(String message) {
        super(message);
    }

    public DownstreamServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
