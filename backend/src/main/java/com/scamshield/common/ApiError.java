package com.scamshield.common;

import java.time.Instant;
import java.util.Map;

/**
 * Standard JSON error body returned by GlobalExceptionHandler and security handlers.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> details
) {
    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, Map.of());
    }
}
