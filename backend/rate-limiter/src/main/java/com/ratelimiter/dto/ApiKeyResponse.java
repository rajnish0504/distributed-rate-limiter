package com.ratelimiter.dto;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Safe API key metadata response. Never exposes the raw key or its hash.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyResponse {

    private Long id;
    private Long customerId;
    private String name;
    private String keyPrefix;
    private boolean active;
    private Instant createdAt;

    
}
