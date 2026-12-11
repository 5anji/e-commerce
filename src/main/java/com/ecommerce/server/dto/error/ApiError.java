package com.ecommerce.server.dto.error;

import java.time.Instant;
import java.util.Map;

/**
 * Error payload returned for requests that fail argument validation.
 * Keeps the shape of Spring's default error body and adds a message plus
 * per-field validation messages.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
}
