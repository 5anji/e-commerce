package com.ecommerce.server.api;

import com.ecommerce.server.dto.auth.AuthResponse;
import com.ecommerce.server.dto.auth.LoginRequest;
import com.ecommerce.server.dto.auth.RegisterRequest;
import com.ecommerce.server.support.ApiResponse;
import com.ecommerce.server.support.ApiTestSupport;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthApiTest extends ApiTestSupport {

    @Test
    void registerReturnsCreatedWithTokenAndUserData() {
        ApiResponse response = post("/api/auth/register",
                new RegisterRequest("new.user@example.com", DEFAULT_PASSWORD));

        assertEquals(201, response.status(), response.body());

        AuthResponse auth = read(response, AuthResponse.class);
        assertNotNull(auth.userId());
        assertEquals("new.user@example.com", auth.email());
        assertEquals("USER", auth.role());
        assertEquals("Bearer", auth.tokenType());
        assertNotNull(auth.token());
        assertFalse(auth.token().isBlank());
    }

    @Test
    void registerNormalizesEmailToLowerCase() {
        ApiResponse response = post("/api/auth/register",
                new RegisterRequest("Mixed.Case@Example.COM", DEFAULT_PASSWORD));

        assertEquals(201, response.status(), response.body());
        assertEquals("mixed.case@example.com", read(response, AuthResponse.class).email());
    }

    @Test
    void registerRejectsDuplicateEmailIgnoringCase() {
        register("duplicate@example.com");

        ApiResponse response = post("/api/auth/register",
                new RegisterRequest("DUPLICATE@example.com", DEFAULT_PASSWORD));

        assertError(response, 409, "Conflict");
    }

    @Test
    void registerRejectsInvalidEmail() {
        ApiResponse response = post("/api/auth/register",
                new RegisterRequest("not-an-email", DEFAULT_PASSWORD));

        assertError(response, 400, "Bad Request");
    }

    @Test
    void registerRejectsTooShortPassword() {
        ApiResponse response = post("/api/auth/register",
                new RegisterRequest("short.password@example.com", "12345"));

        assertError(response, 400, "Bad Request");
    }

    @Test
    void registerRejectsBlankFields() {
        assertError(post("/api/auth/register", new RegisterRequest(null, null)), 400, "Bad Request");
        assertError(post("/api/auth/register", new RegisterRequest("", DEFAULT_PASSWORD)), 400, "Bad Request");
        assertError(post("/api/auth/register", new RegisterRequest("blank@example.com", "")), 400, "Bad Request");
    }

    @Test
    void registerReturnsTokenThatUnlocksProtectedEndpoints() {
        AuthResponse auth = register(uniqueEmail());

        assertEquals(200, get("/api/products", auth.token()).status());
    }

    @Test
    void validationErrorsIncludeFieldMessages() {
        ApiResponse response = post("/api/auth/register",
                new RegisterRequest("not-an-email", "12345"));

        assertError(response, 400, "Bad Request");

        Map<String, Object> body = errorBody(response);
        assertEquals("Validation failed", body.get("message"));

        @SuppressWarnings("unchecked")
        Map<String, String> fieldErrors = (Map<String, String>) body.get("fieldErrors");
        assertEquals("Invalid email", fieldErrors.get("email"));
        assertEquals("Password must contain at least 6 characters", fieldErrors.get("password"));
    }

    @Test
    void loginReturnsTokenAndEchoesUser() {
        AuthResponse registered = register("login.user@example.com");

        ApiResponse response = post("/api/auth/login",
                new LoginRequest("LOGIN.USER@example.com", DEFAULT_PASSWORD));

        assertEquals(200, response.status(), response.body());

        AuthResponse auth = read(response, AuthResponse.class);
        assertEquals(registered.userId(), auth.userId());
        assertEquals("login.user@example.com", auth.email());
        assertEquals("USER", auth.role());
        assertEquals("Bearer", auth.tokenType());
        assertTrue(get("/api/products", auth.token()).status() == 200);
    }

    @Test
    void loginRejectsUnknownEmail() {
        ApiResponse response = post("/api/auth/login",
                new LoginRequest("missing.user@example.com", DEFAULT_PASSWORD));

        assertError(response, 401, "Unauthorized");
    }

    @Test
    void loginRejectsWrongPassword() {
        register("wrong.password@example.com");

        ApiResponse response = post("/api/auth/login",
                new LoginRequest("wrong.password@example.com", "not-the-password"));

        assertError(response, 401, "Unauthorized");
    }

    @Test
    void loginRejectsMalformedPayload() {
        assertError(post("/api/auth/login", new LoginRequest("not-an-email", DEFAULT_PASSWORD)), 400, "Bad Request");
        assertError(post("/api/auth/login", new LoginRequest("valid@example.com", "")), 400, "Bad Request");
        assertError(post("/api/auth/login", new LoginRequest(null, null)), 400, "Bad Request");
    }
}
