package com.ratelimiter.service;

import com.ratelimiter.dto.ApiKeyCreatedResponse;
import com.ratelimiter.dto.ApiKeyResponse;
import com.ratelimiter.dto.CreateApiKeyRequest;
import com.ratelimiter.entity.ApiKey;
import com.ratelimiter.entity.Customer;
import com.ratelimiter.exception.InvalidApiKeyException;
import com.ratelimiter.exception.ResourceNotFoundException;
import com.ratelimiter.repository.ApiKeyRepository;
import com.ratelimiter.repository.CustomerRepository;
import com.ratelimiter.util.ApiKeyUtils;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Business logic for creating, validating, listing, and toggling API keys.
 */
@Service
@RequiredArgsConstructor
public class ApiKeyService {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyService.class);

    private final ApiKeyRepository apiKeyRepository;
    private final CustomerRepository customerRepository;

    @Transactional
    public ApiKeyCreatedResponse createApiKey(CreateApiKeyRequest request) {
        Customer customer;
        if (request.getCustomerId() != null) {
            customer = customerRepository.findById(request.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Customer not found with id: " + request.getCustomerId()));
        } else {
            String uniqueSuffix = java.util.UUID.randomUUID().toString().substring(0, 8);
            customer = customerRepository.save(
                    new Customer("Customer-" + uniqueSuffix, "customer-" + uniqueSuffix + "@example.com"));
        }

        String rawKey = ApiKeyUtils.generateRawKey();
        String keyHash = ApiKeyUtils.hashKey(rawKey);
        String keyPrefix = ApiKeyUtils.extractPrefix(rawKey);

        ApiKey apiKey = new ApiKey(keyHash, keyPrefix, request.getName(), customer);
        ApiKey saved = apiKeyRepository.save(apiKey);

        return new ApiKeyCreatedResponse(
                saved.getId(),
                customer.getId(),
                saved.getName(),
                saved.getKeyPrefix(),
                rawKey,
                saved.isActive(),
                saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> getApiKeysByCustomer(Long customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer not found with id: " + customerId);
        }

        return apiKeyRepository.findByCustomerId(customerId).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Validates an incoming raw API key and returns the active ApiKey entity.
     * Designed for direct reuse by the future Redis rate-limiting filter.
     */
    @Transactional(readOnly = true)
    public ApiKey validateApiKey(String rawApiKey) {
        long startNanos = System.nanoTime();
        long dbLookupNanos = 0L;
        try {
            if (rawApiKey == null || rawApiKey.isBlank()) {
                throw new InvalidApiKeyException("API key is missing");
            }

            String keyHash = ApiKeyUtils.hashKey(rawApiKey.trim());
            long dbStartNanos = System.nanoTime();
            ApiKey apiKey;
            try {
                apiKey = apiKeyRepository.findByKeyHash(keyHash)
                        .orElseThrow(() -> new InvalidApiKeyException("Invalid API key"));
            } finally {
                dbLookupNanos = System.nanoTime() - dbStartNanos;
            }

            if (!apiKey.isActive()) {
                throw new InvalidApiKeyException("API key is inactive");
            }

            // Touch customer id while transaction is open so callers can access it safely
            apiKey.getCustomer().getId();
            return apiKey;
        } finally {
            String reqId = MDC.get("reqId");
            double totalMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            double dbMs = dbLookupNanos / 1_000_000.0;
            log.info("PERF [reqId={} thread={}] ApiKeyService.validateApiKey (inside @Transactional): validateApiKeyBodyMs={} ms, dbLookupMs={} ms",
                    reqId != null ? reqId : "n/a",
                    Thread.currentThread().getName(),
                    String.format("%.2f", totalMs),
                    String.format("%.2f", dbMs));
        }
    }

    @Transactional(readOnly = true)
    public ApiKeyResponse validateAndGetMetadata(String rawApiKey) {
        ApiKey apiKey = validateApiKey(rawApiKey);
        return toResponse(apiKey);
    }

    @Transactional
    public ApiKeyResponse setApiKeyActive(Long apiKeyId, boolean active) {
        ApiKey apiKey = apiKeyRepository.findById(apiKeyId)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found with id: " + apiKeyId));

        apiKey.setActive(active);
        ApiKey updated = apiKeyRepository.save(apiKey);
        return toResponse(updated);
    }

    private ApiKeyResponse toResponse(ApiKey apiKey) {
        return new ApiKeyResponse(
                apiKey.getId(),
                apiKey.getCustomer().getId(),
                apiKey.getName(),
                apiKey.getKeyPrefix(),
                apiKey.isActive(),
                apiKey.getCreatedAt()
        );
    }
}
