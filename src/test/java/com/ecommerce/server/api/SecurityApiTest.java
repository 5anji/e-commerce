package com.ecommerce.server.api;

import com.ecommerce.server.dto.auth.AuthResponse;
import com.ecommerce.server.dto.auth.LoginRequest;
import com.ecommerce.server.dto.auth.RegisterRequest;
import com.ecommerce.server.dto.product.ProductRequest;
import com.ecommerce.server.dto.product.ProductResponse;
import com.ecommerce.server.dto.product.ProductSearchRequest;
import com.ecommerce.server.support.ApiResponse;
import com.ecommerce.server.support.ApiTestSupport;

import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityApiTest extends ApiTestSupport {

    private static final TypeReference<List<ProductResponse>> PRODUCT_LIST = new TypeReference<>() {};

    @Test
    void protectedEndpointsRejectRequestsWithoutToken() {
        assertError(get("/api/products"), 403, "Forbidden");
        assertError(get("/api/products/1"), 403, "Forbidden");
        assertError(get("/api/categories"), 403, "Forbidden");
        assertError(get("/api/brands"), 403, "Forbidden");
        assertError(
                post("/api/products",
                        new ProductRequest("Anonymous", null, BigDecimal.ONE, 1, null, null)),
                403,
                "Forbidden"
        );
        assertError(
                post("/api/products/search",
                        new ProductSearchRequest(null, null, null, null, null, null)),
                403,
                "Forbidden"
        );
    }

    @Test
    void protectedEndpointsRejectMalformedToken() {
        assertError(get("/api/products", "not-a-jwt"), 403, "Forbidden");
        assertError(get("/api/products", "eyJhbGciOiJIUzUxMiJ9.broken.signature"), 403, "Forbidden");
    }

    @Test
    void tokenForDeletedUserIsRejected() {
        AuthResponse auth = register(uniqueEmail());

        userRepository.findByEmail(auth.email()).ifPresent(userRepository::delete);

        assertError(get("/api/products", auth.token()), 403, "Forbidden");
    }

    @Test
    void authEndpointsRemainPublic() {
        assertError(
                post("/api/auth/login", new LoginRequest("nobody@example.com", "whatever")),
                401,
                "Unauthorized"
        );
        assertEquals(
                201,
                post("/api/auth/register", new RegisterRequest(uniqueEmail(), DEFAULT_PASSWORD)).status()
        );
    }

    @Test
    void validTokenGrantsAccessToProtectedEndpoints() {
        String token = newUserToken();

        ApiResponse response = get("/api/products", token);

        assertEquals(200, response.status(), response.body());
        List<ProductResponse> products = jsonMapper.readValue(response.body(), PRODUCT_LIST);
        assertTrue(products.isEmpty());
    }
}
