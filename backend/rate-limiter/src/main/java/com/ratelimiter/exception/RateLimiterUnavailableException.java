package com.ratelimiter.exception;

/**
 * Thrown when the distributed rate limiter backend (Redis) is unavailable.
 * Ensures the system fails closed rather than silently allowing unlimited traffic.
 */
public class RateLimiterUnavailableException extends RuntimeException {

    public RateLimiterUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public RateLimiterUnavailableException(String message) {
        super(message);
    }
}
