package com.ratelimiter.exception;

/**
 * Thrown when an incoming API key is missing, invalid, or inactive.
 */
public class InvalidApiKeyException extends RuntimeException {

    public InvalidApiKeyException(String message) {
        super(message);
    }
}
