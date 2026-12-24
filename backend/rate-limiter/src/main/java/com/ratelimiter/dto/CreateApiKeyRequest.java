package com.ratelimiter.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request payload for creating a new API key for a customer.
 */
@Data
public class CreateApiKeyRequest {

    private Long customerId;

    @Size(max = 100, message = "name must not exceed 100 characters")
    private String name;

    

    
}
