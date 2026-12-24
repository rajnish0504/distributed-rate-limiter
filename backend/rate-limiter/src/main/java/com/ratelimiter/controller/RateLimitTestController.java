package com.ratelimiter.controller;

import com.ratelimiter.entity.ApiKey;
import com.ratelimiter.ratelimit.RateLimitResult;
import com.ratelimiter.service.ApiKeyService;
import com.ratelimiter.service.RateLimiterService;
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
        // Step 1: Authenticate first. Missing, invalid, or inactive keys throw InvalidApiKeyException (401)
        // and never create a rate-limit bucket.
        ApiKey apiKey = apiKeyService.validateApiKey(rawApiKey);

        // Step 2: Check and consume 1 token from this API key's bucket.
        RateLimitResult result = rateLimiterService.tryConsume(apiKey.getId());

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
    }
}
