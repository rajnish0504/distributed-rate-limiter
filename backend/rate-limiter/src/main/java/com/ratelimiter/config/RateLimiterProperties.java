package com.ratelimiter.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Binds rate-limiter settings from application.properties.
 * Validated on startup so invalid values (0 or negative) fail fast.
 */
@Component
@Validated
@ConfigurationProperties(prefix = "rate-limiter")
public class RateLimiterProperties {

    @Min(value = 1, message = "rate-limiter.capacity must be at least 1")
    private long capacity = 20;

    @Min(value = 1, message = "rate-limiter.refill-rate-per-minute must be at least 1")
    private long refillRatePerMinute = 100;

    public long getCapacity() {
        return capacity;
    }

    public void setCapacity(long capacity) {
        this.capacity = capacity;
    }

    public long getRefillRatePerMinute() {
        return refillRatePerMinute;
    }

    public void setRefillRatePerMinute(long refillRatePerMinute) {
        this.refillRatePerMinute = refillRatePerMinute;
    }

    /**
     * Converts the per-minute limit to tokens per second using floating-point division.
     */
    public double getRefillRatePerSecond() {
        return (double) refillRatePerMinute / 60.0;
    }
}
