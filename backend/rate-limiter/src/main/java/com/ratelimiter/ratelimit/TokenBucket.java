package com.ratelimiter.ratelimit;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Thread-safe Token Bucket implementation using a monotonic clock.
 * One instance tracks the state for a single API key.
 */
public class TokenBucket {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private final long capacity;
    private final double refillRatePerSecond;
    private final double refillRatePerNano;
    private final LongSupplier nanoTimeSupplier;

    private double availableTokens;
    private long lastRefillNanos;

    public TokenBucket(long capacity, double refillRatePerSecond) {
        this(capacity, refillRatePerSecond, System::nanoTime);
    }

    public TokenBucket(long capacity, double refillRatePerSecond, LongSupplier nanoTimeSupplier) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be greater than 0");
        }
        if (refillRatePerSecond <= 0) {
            throw new IllegalArgumentException("refillRatePerSecond must be greater than 0");
        }
        this.capacity = capacity;
        this.refillRatePerSecond = refillRatePerSecond;
        this.refillRatePerNano = refillRatePerSecond / NANOS_PER_SECOND;
        this.nanoTimeSupplier = Objects.requireNonNull(nanoTimeSupplier, "nanoTimeSupplier must not be null");
        this.availableTokens = capacity;
        this.lastRefillNanos = nanoTimeSupplier.getAsLong();
    }

    /**
     * Refills tokens based on elapsed time and tries to consume 1 token.
     * Rejected requests do not consume any tokens.
     */
    public synchronized RateLimitResult tryConsume() {
        refill();

        if (availableTokens >= 1.0) {
            availableTokens -= 1.0;
            return RateLimitResult.allowed((long) Math.floor(availableTokens));
        }

        double missingTokens = 1.0 - availableTokens;
        double secondsToWait = missingTokens / refillRatePerSecond;
        long retryAfterSeconds = Math.max(1L, (long) Math.ceil(secondsToWait));
        return RateLimitResult.rejected(retryAfterSeconds);
    }

    private void refill() {
        long now = nanoTimeSupplier.getAsLong();
        long elapsedNanos = now - lastRefillNanos;

        if (elapsedNanos <= 0) {
            return;
        }

        double tokensToAdd = elapsedNanos * refillRatePerNano;
        availableTokens = Math.min(capacity, availableTokens + tokensToAdd);
        lastRefillNanos = now;
    }
}
