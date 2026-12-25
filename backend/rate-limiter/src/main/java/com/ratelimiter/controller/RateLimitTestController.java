package com.ratelimiter.controller;

import com.ratelimiter.entity.ApiKey;
import com.ratelimiter.ratelimit.RateLimitResult;
import com.ratelimiter.service.ApiKeyService;
import com.ratelimiter.service.RateLimiterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Test endpoint demonstrating API key authentication followed by Token Bucket rate limiting.
 */
@RestController
@RequestMapping("/api/v1/test")
public class RateLimitTestController {

    private static final Logger log = LoggerFactory.getLogger(RateLimitTestController.class);

    private final ApiKeyService apiKeyService;
    private final RateLimiterService rateLimiterService;

    public RateLimitTestController(ApiKeyService apiKeyService, RateLimiterService rateLimiterService) {
        this.apiKeyService = apiKeyService;
        this.rateLimiterService = rateLimiterService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> testRateLimit(
            @RequestHeader(value = "X-API-Key", required = false) String rawApiKey
    ) {
        String reqId = MDC.get("reqId");
        String resolvedReqId = reqId != null ? reqId : "n/a";
        String threadName = Thread.currentThread().getName();

        long controllerStartNanos = System.nanoTime();
        long apiKeyCallNanos = 0L;
        long rateLimitNanos = 0L;
        try {
            // Step 1: Authenticate first. Missing, invalid, or inactive keys throw InvalidApiKeyException (401)
            // and never create a rate-limit bucket.
            long apiKeyCallStartNanos = System.nanoTime();
            ApiKey apiKey;
            try {
                apiKey = apiKeyService.validateApiKey(rawApiKey);
            } finally {
                apiKeyCallNanos = System.nanoTime() - apiKeyCallStartNanos;
            }

            // Step 2: Check and consume 1 token from this API key's bucket.
            long rateLimitStartNanos = System.nanoTime();
            RateLimitResult result;
            try {
                result = rateLimiterService.tryConsume(apiKey.getId());
            } finally {
                rateLimitNanos = System.nanoTime() - rateLimitStartNanos;
            }

            if (result.allowed()) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("status", HttpStatus.OK.value());
                body.put("message", "Request allowed");
                body.put("remainingTokens", result.remainingTokens());

                return ResponseEntity.ok()
                        .header("X-RateLimit-Remaining", String.valueOf(result.remainingTokens()))
                        .body(body);
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
            body.put("error", "Too Many Requests");
            body.put("message", "Rate limit exceeded. Try again later.");
            body.put("retryAfterSeconds", result.retryAfterSeconds());

            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(result.retryAfterSeconds()))
                    .body(body);
        } finally {
            double controllerTotalMs = (System.nanoTime() - controllerStartNanos) / 1_000_000.0;
            double apiKeyServiceCallMs = apiKeyCallNanos / 1_000_000.0;
            double rateLimitMs = rateLimitNanos / 1_000_000.0;
            log.info("PERF [reqId={} thread={}] RateLimitTestController: controllerTotalMs={} ms, apiKeyCallIncludingTxMs={} ms, rateLimitMs={} ms",
                    resolvedReqId,
                    threadName,
                    String.format("%.2f", controllerTotalMs),
                    String.format("%.2f", apiKeyServiceCallMs),
                    String.format("%.2f", rateLimitMs));
        }
    }
}
