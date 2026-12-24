package com.ratelimiter.service;

import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.exception.RateLimiterUnavailableException;
import com.ratelimiter.ratelimit.RateLimitResult;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Distributed Token Bucket rate limiter backed by Redis and an atomic Lua script.
 */
@Service
public class RedisRateLimiterService implements RateLimiterService {

    private static final String BUCKET_KEY_PREFIX = "rate_limit:bucket:";
    private static final long MIN_TTL_SECONDS = 60L;

    private final StringRedisTemplate stringRedisTemplate;
    private final RateLimiterProperties properties;
    private final DefaultRedisScript<List> tokenBucketScript;

    public RedisRateLimiterService(StringRedisTemplate stringRedisTemplate, RateLimiterProperties properties) {
        this.stringRedisTemplate = Objects.requireNonNull(stringRedisTemplate, "stringRedisTemplate must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.tokenBucketScript = new DefaultRedisScript<>();
        this.tokenBucketScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("scripts/token_bucket.lua")));
        this.tokenBucketScript.setResultType(List.class);
    }

    @Override
    public RateLimitResult tryConsume(Long apiKeyId) {
        if (apiKeyId == null) {
            throw new IllegalArgumentException("apiKeyId must not be null");
        }

        String key = BUCKET_KEY_PREFIX + apiKeyId;
        long capacity = properties.getCapacity();
        double refillRatePerSecond = properties.getRefillRatePerSecond();
        long ttlSeconds = Math.max(MIN_TTL_SECONDS, (long) Math.ceil(capacity / refillRatePerSecond) * 2L);

        List<?> result;
        try {
            result = stringRedisTemplate.execute(
                    tokenBucketScript,
                    Collections.singletonList(key),
                    String.valueOf(capacity),
                    String.valueOf(refillRatePerSecond),
                    String.valueOf(ttlSeconds)
            );
        } catch (DataAccessException ex) {
            throw new RateLimiterUnavailableException("Rate limiter service is temporarily unavailable", ex);
        }

        if (result == null || result.size() < 3) {
            throw new RateLimiterUnavailableException("Unexpected response from rate limiter backend");
        }

        long allowedFlag = ((Number) result.get(0)).longValue();
        long remainingTokens = ((Number) result.get(1)).longValue();
        long retryAfterSeconds = ((Number) result.get(2)).longValue();

        if (allowedFlag == 1L) {
            return RateLimitResult.allowed(remainingTokens);
        }
        return RateLimitResult.rejected(retryAfterSeconds);
    }
}
