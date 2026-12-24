package com.ratelimiter.exception;

/**
 * Thrown when a requested resource (e.g., Customer or ApiKey) does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
