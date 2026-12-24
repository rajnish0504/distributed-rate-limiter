package com.ratelimiter.controller;

import com.ratelimiter.dto.ApiKeyCreatedResponse;
import com.ratelimiter.dto.ApiKeyResponse;
import com.ratelimiter.dto.CreateApiKeyRequest;
import com.ratelimiter.service.ApiKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for managing and validating API keys.
 */
@RestController
@RequestMapping("/api/v1/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    @PostMapping
    public ResponseEntity<ApiKeyCreatedResponse> createApiKey(@Valid @RequestBody CreateApiKeyRequest request) {
        ApiKeyCreatedResponse response = apiKeyService.createApiKey(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/check")
    public ResponseEntity<ApiKeyResponse> checkApiKey(@RequestHeader("X-API-Key") String apiKey) {
        return ResponseEntity.ok(apiKeyService.validateAndGetMetadata(apiKey));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<ApiKeyResponse>> getApiKeysByCustomer(@PathVariable Long customerId) {
        return ResponseEntity.ok(apiKeyService.getApiKeysByCustomer(customerId));
    }

    @GetMapping("/validate")
    public ResponseEntity<ApiKeyResponse> validateApiKey(@RequestHeader("X-API-Key") String apiKey) {
        return ResponseEntity.ok(apiKeyService.validateAndGetMetadata(apiKey));
    }

    @PatchMapping("/{id}/activate")
    public ResponseEntity<ApiKeyResponse> activateApiKey(@PathVariable Long id) {
        return ResponseEntity.ok(apiKeyService.setApiKeyActive(id, true));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiKeyResponse> deactivateApiKey(@PathVariable Long id) {
        return ResponseEntity.ok(apiKeyService.setApiKeyActive(id, false));
    }
}
