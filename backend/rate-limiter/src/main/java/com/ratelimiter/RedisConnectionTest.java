package com.ratelimiter;

import jakarta.annotation.PostConstruct;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Verifies Redis connectivity on application startup by writing and reading a test key.
 */
@Component
public class RedisConnectionTest {

    private static final String TEST_KEY = "connection-test";
    private static final String TEST_VALUE = "Redis Connected!";

    private final StringRedisTemplate stringRedisTemplate;

    public RedisConnectionTest(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @PostConstruct
    public void testConnection() {
        stringRedisTemplate.opsForValue().set(TEST_KEY, TEST_VALUE);
        String response = stringRedisTemplate.opsForValue().get(TEST_KEY);
        System.out.println("Redis Response: " + response);
    }
}
