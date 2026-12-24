package com.ratelimiter.ratelimit;

import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.service.InMemoryRateLimiterService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenBucketTest {

    private static final long CAPACITY = 20L;
    private static final double REFILL_RATE_PER_SECOND = 100.0 / 60.0;
    private static final long ONE_SECOND_NANOS = 1_000_000_000L;

    @Test
    void firstTwentyRequestsAreAllowedWhenBucketStartsFull() {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucket bucket = new TokenBucket(CAPACITY, REFILL_RATE_PER_SECOND, fakeClock::get);

        for (int i = 0; i < CAPACITY; i++) {
            RateLimitResult result = bucket.tryConsume();
            assertTrue(result.allowed(), "Request " + (i + 1) + " should be allowed");
            assertEquals(CAPACITY - 1 - i, result.remainingTokens());
        }
    }

    @Test
    void twentyFirstRequestIsRejectedWithoutRefillAndDoesNotConsumeTokens() {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucket bucket = new TokenBucket(CAPACITY, REFILL_RATE_PER_SECOND, fakeClock::get);

        for (int i = 0; i < CAPACITY; i++) {
            assertTrue(bucket.tryConsume().allowed());
        }

        RateLimitResult rejected = bucket.tryConsume();
        assertFalse(rejected.allowed());
        assertEquals(0L, rejected.remainingTokens());
        assertEquals(1L, rejected.retryAfterSeconds());

        // Advancing 600ms refills 1.0 token (1.6667 * 0.6 = 1.0);
        // proves the rejected request did not push the bucket negative.
        fakeClock.addAndGet(600_000_000L);
        assertTrue(bucket.tryConsume().allowed());
    }

    @Test
    void tokensRefillOverTimeAndCapAtCapacity() {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucket bucket = new TokenBucket(CAPACITY, REFILL_RATE_PER_SECOND, fakeClock::get);

        // Drain all 20 tokens
        for (int i = 0; i < CAPACITY; i++) {
            assertTrue(bucket.tryConsume().allowed());
        }
        assertFalse(bucket.tryConsume().allowed());

        // Advance 60 seconds (would earn 100 tokens, but must cap at capacity = 20)
        fakeClock.addAndGet(60L * ONE_SECOND_NANOS);

        RateLimitResult firstAfterRefill = bucket.tryConsume();
        assertTrue(firstAfterRefill.allowed());
        assertEquals(CAPACITY - 1, firstAfterRefill.remainingTokens());
    }

    @Test
    void differentApiKeysHaveIndependentBuckets() {
        AtomicLong fakeClock = new AtomicLong(0L);
        RateLimiterProperties properties = new RateLimiterProperties();
        properties.setCapacity(CAPACITY);
        properties.setRefillRatePerMinute(100);

        InMemoryRateLimiterService service = new InMemoryRateLimiterService(properties, fakeClock::get);

        // Exhaust API key 1
        for (int i = 0; i < CAPACITY; i++) {
            assertTrue(service.tryConsume(1L).allowed());
        }
        assertFalse(service.tryConsume(1L).allowed());

        // API key 2 must still have its full 20-token bucket
        RateLimitResult key2Result = service.tryConsume(2L);
        assertTrue(key2Result.allowed());
        assertEquals(CAPACITY - 1, key2Result.remainingTokens());
    }

    @Test
    void concurrentRequestsDoNotConsumeSameTokenTwice() throws Exception {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucket bucket = new TokenBucket(CAPACITY, REFILL_RATE_PER_SECOND, fakeClock::get);

        int totalThreads = 50;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < totalThreads; i++) {
            futures.add(executor.submit(() -> {
                startGate.await();
                RateLimitResult result = bucket.tryConsume();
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

        assertEquals(CAPACITY, allowedCount.get());
        assertEquals(totalThreads - CAPACITY, rejectedCount.get());
    }
}
