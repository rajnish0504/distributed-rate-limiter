package com.ratelimiter.service;

import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.ratelimit.RateLimitResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for RedisRateLimiterService against the local Redis instance on localhost:6379.
 */
class RedisRateLimiterServiceTest {

    private static final long TEST_KEY_A = 900001L;
    private static final long TEST_KEY_B = 900002L;

    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redisTemplate;
    private RateLimiterProperties properties;
    private RedisRateLimiterService rateLimiterService;

    @BeforeEach
    void setUp() {
        connectionFactory = new LettuceConnectionFactory("localhost", 6379);
        connectionFactory.afterPropertiesSet();

        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();

        properties = new RateLimiterProperties();
        properties.setCapacity(20);
        properties.setRefillRatePerMinute(100);

        rateLimiterService = new RedisRateLimiterService(redisTemplate, properties);
        cleanupKeys();
    }

    @AfterEach
    void tearDown() {
        cleanupKeys();
        connectionFactory.destroy();
    }

    private void cleanupKeys() {
        redisTemplate.delete("rate_limit:bucket:" + TEST_KEY_A);
        redisTemplate.delete("rate_limit:bucket:" + TEST_KEY_B);
    }

    @Test
    void firstRequestIsAllowed() {
        RateLimitResult result = rateLimiterService.tryConsume(TEST_KEY_A);
        assertTrue(result.allowed());
        assertEquals(19L, result.remainingTokens());
    }

    @Test
    void fiveRapidRequestsReturnDecreasingTokenCounts() {
        for (int i = 0; i < 5; i++) {
            RateLimitResult result = rateLimiterService.tryConsume(TEST_KEY_A);
            assertTrue(result.allowed());
            assertEquals(19L - i, result.remainingTokens());
        }
    }

    @Test
    void burstCapacityIsRespectedAndRequestsRejectedAfterExhaustion() {
        for (int i = 0; i < 20; i++) {
            RateLimitResult result = rateLimiterService.tryConsume(TEST_KEY_A);
            assertTrue(result.allowed(), "Request " + (i + 1) + " should be allowed");
            assertEquals(19L - i, result.remainingTokens(), "Remaining tokens should decrease on each rapid request");
        }

        RateLimitResult rejected = rateLimiterService.tryConsume(TEST_KEY_A);
        assertFalse(rejected.allowed());
        assertEquals(0L, rejected.remainingTokens());
        assertTrue(rejected.retryAfterSeconds() >= 1L);
    }

    @Test
    void tokensRefillOverTime() throws InterruptedException {
        for (int i = 0; i < 20; i++) {
            assertTrue(rateLimiterService.tryConsume(TEST_KEY_A).allowed());
        }
        assertFalse(rateLimiterService.tryConsume(TEST_KEY_A).allowed());

        // At 100 req/min (~1.667 tokens/sec), 1 token refills every 600ms.
        Thread.sleep(700L);

        RateLimitResult afterRefill = rateLimiterService.tryConsume(TEST_KEY_A);
        assertTrue(afterRefill.allowed());
    }

    @Test
    void differentApiKeysHaveIndependentBuckets() {
        for (int i = 0; i < 20; i++) {
            assertTrue(rateLimiterService.tryConsume(TEST_KEY_A).allowed());
        }
        assertFalse(rateLimiterService.tryConsume(TEST_KEY_A).allowed());

        RateLimitResult keyBResult = rateLimiterService.tryConsume(TEST_KEY_B);
        assertTrue(keyBResult.allowed());
        assertEquals(19L, keyBResult.remainingTokens());
    }

    @Test
    void multipleServiceInstancesShareSameRedisBucket() {
        RedisRateLimiterService instanceOne = new RedisRateLimiterService(redisTemplate, properties);
        RedisRateLimiterService instanceTwo = new RedisRateLimiterService(redisTemplate, properties);

        // Consume 10 tokens from instanceOne and 10 tokens from instanceTwo
        for (int i = 0; i < 10; i++) {
            assertTrue(instanceOne.tryConsume(TEST_KEY_A).allowed());
            assertTrue(instanceTwo.tryConsume(TEST_KEY_A).allowed());
        }

        // 21st request on either instance must be rejected because they share Redis state
        assertFalse(instanceOne.tryConsume(TEST_KEY_A).allowed());
        assertFalse(instanceTwo.tryConsume(TEST_KEY_A).allowed());
    }

    @Test
    void concurrentRequestsDoNotExceedBucketCapacity() throws Exception {
        int totalThreads = 50;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < totalThreads; i++) {
            futures.add(executor.submit(() -> {
                startGate.await();
                RateLimitResult result = rateLimiterService.tryConsume(TEST_KEY_A);
                if (result.allowed()) {
                    allowedCount.incrementAndGet();
                } else {
                    rejectedCount.incrementAndGet();
                }
                return null;
            }));
        }

        startGate.countDown();
        for (Future<?> future : futures) {
            future.get();
        }
        executor.shutdown();

        assertEquals(20, allowedCount.get());
        assertEquals(30, rejectedCount.get());
    }
}
