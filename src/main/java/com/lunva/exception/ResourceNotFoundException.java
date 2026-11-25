package com.lunva.exception;

/**
 * Thrown when a requested LUNVA product, order, payment, or saved card cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
