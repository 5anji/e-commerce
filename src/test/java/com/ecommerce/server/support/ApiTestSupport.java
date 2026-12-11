package com.ecommerce.server.support;

import com.ecommerce.server.dto.auth.AuthResponse;
import com.ecommerce.server.dto.auth.LoginRequest;
import com.ecommerce.server.dto.auth.RegisterRequest;
import com.ecommerce.server.dto.brand.BrandRequest;
import com.ecommerce.server.dto.brand.BrandResponse;
import com.ecommerce.server.dto.category.CategoryRequest;
import com.ecommerce.server.dto.category.CategoryResponse;
import com.ecommerce.server.dto.product.ProductRequest;
import com.ecommerce.server.dto.product.ProductResponse;
import com.ecommerce.server.repository.BrandRepository;
import com.ecommerce.server.repository.CategoryRepository;
import com.ecommerce.server.repository.ProductRepository;
import com.ecommerce.server.repository.UserRepository;
import com.ecommerce.server.service.ProductSearchCacheService;

import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Base class for HTTP-level API tests.
 *
 * Boots the application on a random port, talks to it over real HTTP, and keeps
 * the {@code test} profile so the dedicated test database is used.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class ApiTestSupport {

    protected static final String DEFAULT_PASSWORD = "secret123";

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @LocalServerPort
    protected int port;

    @Autowired
    protected JsonMapper jsonMapper;

    @Autowired
    protected ProductRepository productRepository;

    @Autowired
    protected BrandRepository brandRepository;

    @Autowired
    protected CategoryRepository categoryRepository;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected StringRedisTemplate redisTemplate;

    @BeforeEach
    protected void resetState() {
        productRepository.deleteAll();
        brandRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        clearSearchCache();
    }

    // ---------------------------------------------------------------------
    // HTTP helpers
    // ---------------------------------------------------------------------

    protected ApiResponse get(String path) {
        return request("GET", path, null, null);
    }

    protected ApiResponse get(String path, String token) {
        return request("GET", path, null, token);
    }

    protected ApiResponse post(String path, Object body) {
        return request("POST", path, body, null);
    }

    protected ApiResponse post(String path, Object body, String token) {
        return request("POST", path, body, token);
    }

    protected ApiResponse patch(String path, Object body, String token) {
        return request("PATCH", path, body, token);
    }

    protected ApiResponse put(String path, Object body, String token) {
        return request("PUT", path, body, token);
    }

    protected ApiResponse delete(String path, String token) {
        return request("DELETE", path, null, token);
    }

    private ApiResponse request(String method, String path, Object body, String token) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json");

        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }

        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)));
        }

        try {
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return new ApiResponse(response.statusCode(), response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("HTTP " + method + " " + path + " was interrupted", ex);
        } catch (IOException ex) {
            throw new IllegalStateException("HTTP " + method + " " + path + " failed", ex);
        }
    }

    // ---------------------------------------------------------------------
    // Assertion / deserialization helpers
    // ---------------------------------------------------------------------

    protected <T> T read(ApiResponse response, Class<T> type) {
        return jsonMapper.readValue(response.body(), type);
    }

    protected Map<String, Object> errorBody(ApiResponse response) {
        return jsonMapper.readValue(response.body(), MAP_TYPE);
    }

    protected void assertError(ApiResponse response, int expectedStatus) {
        assertError(response, expectedStatus, null);
    }

    protected void assertError(ApiResponse response, int expectedStatus, String expectedReason) {
        assertEquals(expectedStatus, response.status(), response.body());

        Map<String, Object> body = errorBody(response);
        assertEquals(expectedStatus, ((Number) body.get("status")).intValue(), response.body());

        if (expectedReason != null) {
            assertEquals(expectedReason, body.get("error"), response.body());
        }
    }

    protected static void assertDecimal(String expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, actual.compareTo(new BigDecimal(expected)),
                "expected " + expected + " but was " + actual);
    }

    // ---------------------------------------------------------------------
    // Fixture helpers
    // ---------------------------------------------------------------------

    protected String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    protected AuthResponse register(String email) {
        ApiResponse response = post("/api/auth/register", new RegisterRequest(email, DEFAULT_PASSWORD));
        assertEquals(201, response.status(), response.body());
        return read(response, AuthResponse.class);
    }

    protected String newUserToken() {
        return register(uniqueEmail()).token();
    }

    protected AuthResponse login(String email, String password) {
        ApiResponse response = post("/api/auth/login", new LoginRequest(email, password));
        assertEquals(200, response.status(), response.body());
        return read(response, AuthResponse.class);
    }

    protected CategoryResponse createCategory(String name, String token) {
        ApiResponse response = post("/api/categories", new CategoryRequest(name), token);
        assertEquals(201, response.status(), response.body());
        return read(response, CategoryResponse.class);
    }

    protected BrandResponse createBrand(String name, String country, String rating, String token) {
        BigDecimal parsedRating = rating == null ? null : new BigDecimal(rating);
        ApiResponse response = post("/api/brands", new BrandRequest(name, country, parsedRating, null), token);
        assertEquals(201, response.status(), response.body());
        return read(response, BrandResponse.class);
    }

    protected ProductResponse createProduct(
            String name,
            String price,
            Integer stock,
            Long categoryId,
            Long brandId,
            String token
    ) {
        ApiResponse response = post(
                "/api/products",
                new ProductRequest(name, null, new BigDecimal(price), stock, categoryId, brandId),
                token
        );
        assertEquals(201, response.status(), response.body());
        return read(response, ProductResponse.class);
    }

    // ---------------------------------------------------------------------
    // Cache helpers
    // ---------------------------------------------------------------------

    protected void clearSearchCache() {
        try {
            Set<String> keys = redisTemplate.keys(ProductSearchCacheService.KEY_PREFIX + "*");

            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (DataAccessException ex) {
            // The application tolerates a missing Redis; so do the tests.
        }
    }
}
