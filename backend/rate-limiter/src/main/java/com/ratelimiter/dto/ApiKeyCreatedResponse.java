package com.ratelimiter.dto;

import java.time.Instant;

import lombok.Data;

/**
 * Response returned ONLY when a new API key is created.
 * Contains the raw API key once; it is never stored or returned again.
 */
@Data
public class ApiKeyCreatedResponse {

    private Long id;
    private Long customerId;
    private String name;
    private String keyPrefix;
    private String apiKey;
    private boolean active;
    private Instant createdAt;

    public ApiKeyCreatedResponse(
            Long id,
            Long customerId,
            String name,
            String keyPrefix,
            String apiKey,
            boolean active,
            Instant createdAt
    ) {
        this.id = id;
        this.customerId = customerId;
        this.name = name;
        this.keyPrefix = keyPrefix;
        this.apiKey = apiKey;
        this.active = active;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getName() {
        return name;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public String getApiKey() {
        return apiKey;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
