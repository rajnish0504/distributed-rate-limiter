package com.ratelimiter.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Utility for generating cryptographically secure API keys and computing SHA-256 hashes.
 */
public final class ApiKeyUtils {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String KEY_PREFIX = "rl_live_";
    private static final int KEY_BYTE_LENGTH = 32;

    private ApiKeyUtils() {
    }

    /**
     * Generates a new random API key with a recognizable prefix.
     */
    public static String generateRawKey() {
        byte[] randomBytes = new byte[KEY_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        return KEY_PREFIX + token;
    }

    /**
     * Extracts a short non-secret prefix for display purposes.
     */
    public static String extractPrefix(String rawKey) {
        int end = Math.min(rawKey.length(), 12);
        return rawKey.substring(0, end);
    }

    /**
     * Computes the SHA-256 hex digest (64 characters) of the given raw API key.
     */
    public static String hashKey(String rawKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
