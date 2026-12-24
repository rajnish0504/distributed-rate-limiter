package com.ratelimiter.service;

import com.ratelimiter.ratelimit.RateLimitResult;

/**
 * Contract for checking and consuming rate-limit tokens for a validated API key.
 * Allows swapping the in-memory implementation with Redis in Phase 5 without changing controllers.
 */
public interface RateLimiterService {

    RateLimitResult tryConsume(Long apiKeyId);
}
