package com.ratelimiter.service;

import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.ratelimit.RateLimitResult;
import com.ratelimiter.ratelimit.TokenBucket;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Thread-safe, single-instance in-memory rate limiter backed by ConcurrentHashMap.
 * Temporary for Phase 4; will be replaced by a Redis-backed implementation in Phase 5.
 */
@Service
public class InMemoryRateLimiterService implements RateLimiterService {

    private final RateLimiterProperties properties;
    private final LongSupplier nanoTimeSupplier;
    private final ConcurrentHashMap<Long, TokenBucket> buckets = new ConcurrentHashMap<>();

    @Autowired
    public InMemoryRateLimiterService(RateLimiterProperties properties) {
        this(properties, System::nanoTime);
    }

    public InMemoryRateLimiterService(RateLimiterProperties properties, LongSupplier nanoTimeSupplier) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.nanoTimeSupplier = Objects.requireNonNull(nanoTimeSupplier, "nanoTimeSupplier must not be null");
    }

    @Override
    public RateLimitResult tryConsume(Long apiKeyId) {
        if (apiKeyId == null) {
            throw new IllegalArgumentException("apiKeyId must not be null");
        }

        TokenBucket bucket = buckets.computeIfAbsent(
                apiKeyId,
                id -> new TokenBucket(
                        properties.getCapacity(),
                        properties.getRefillRatePerSecond(),
                        nanoTimeSupplier
                )
        );

        return bucket.tryConsume();
    }
}
