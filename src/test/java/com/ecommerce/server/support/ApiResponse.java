package com.ecommerce.server.support;

/**
 * Raw HTTP response captured by {@link ApiTestSupport}.
 */
public record ApiResponse(int status, String body) {
}
