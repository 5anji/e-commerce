package com.ecommerce.server.api;

import com.ecommerce.server.dto.brand.BrandRequest;
import com.ecommerce.server.dto.brand.BrandResponse;
import com.ecommerce.server.dto.brand.BrandUpdateRequest;
import com.ecommerce.server.dto.category.CategoryRequest;
import com.ecommerce.server.dto.category.CategoryResponse;
import com.ecommerce.server.support.ApiResponse;
import com.ecommerce.server.support.ApiTestSupport;

import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrandCategoryApiTest extends ApiTestSupport {

    private static final TypeReference<List<BrandResponse>> BRAND_LIST = new TypeReference<>() {};
    private static final TypeReference<List<CategoryResponse>> CATEGORY_LIST = new TypeReference<>() {};

    // ---------------------------------------------------------------------
    // Categories
    // ---------------------------------------------------------------------

    @Test
    void createCategoryReturnsCreatedEntity() {
        String token = newUserToken();

        ApiResponse response = post("/api/categories", new CategoryRequest("Electronics"), token);

        assertEquals(201, response.status(), response.body());
        CategoryResponse category = read(response, CategoryResponse.class);
        assertEquals("Electronics", category.name());
        assertTrue(category.id() > 0);
    }

    @Test
    void categoryCanBeReadBackByIdAndInList() {
        String token = newUserToken();
        CategoryResponse created = createCategory("Books", token);

        ApiResponse byId = get("/api/categories/" + created.id(), token);
        assertEquals(200, byId.status(), byId.body());
        assertEquals(created, read(byId, CategoryResponse.class));

        ApiResponse list = get("/api/categories", token);
        assertEquals(200, list.status(), list.body());
        assertTrue(jsonMapper.readValue(list.body(), CATEGORY_LIST).contains(created));
    }

    @Test
    void createCategoryRejectsDuplicateNameIgnoringCase() {
        String token = newUserToken();
        createCategory("Electronics", token);

        assertError(post("/api/categories", new CategoryRequest("ELECTRONICS"), token), 409, "Conflict");
    }

    @Test
    void createCategoryRejectsBlankName() {
        String token = newUserToken();

        assertError(post("/api/categories", new CategoryRequest(""), token), 400, "Bad Request");
        assertError(post("/api/categories", new CategoryRequest(null), token), 400, "Bad Request");
    }

    @Test
    void missingCategoryReturnsNotFound() {
        String token = newUserToken();

        assertError(get("/api/categories/999999", token), 404, "Not Found");
        assertError(delete("/api/categories/999999", token), 404, "Not Found");
    }

    @Test
    void deleteCategoryRemovesIt() {
        String token = newUserToken();
        CategoryResponse category = createCategory("Temporary", token);

        ApiResponse response = delete("/api/categories/" + category.id(), token);

        assertEquals(204, response.status(), response.body());
        assertEquals("", response.body());
        assertError(get("/api/categories/" + category.id(), token), 404, "Not Found");
    }

    @Test
    void deleteCategoryStillLinkedToProductIsRejected() {
        String token = newUserToken();
        CategoryResponse category = createCategory("Linked", token);
        createProduct("Linked product", "10.00", 1, category.id(), null, token);

        assertError(delete("/api/categories/" + category.id(), token), 409, "Conflict");
    }

    // ---------------------------------------------------------------------
    // Brands
    // ---------------------------------------------------------------------

    @Test
    void createBrandReturnsCreatedEntity() {
        String token = newUserToken();

        ApiResponse response = post("/api/brands",
                new BrandRequest("Acme", "US", new BigDecimal("4.5"), "Acme description"), token);

        assertEquals(201, response.status(), response.body());
        BrandResponse brand = read(response, BrandResponse.class);
        assertEquals("Acme", brand.name());
        assertEquals("US", brand.country());
        assertDecimal("4.50", brand.rating());
        assertEquals("Acme description", brand.description());
        assertTrue(brand.id() > 0);
    }

    @Test
    void createBrandWithoutRatingLeavesItNull() {
        String token = newUserToken();

        ApiResponse response = post("/api/brands", new BrandRequest("Acme", "US", null, null), token);

        assertEquals(201, response.status(), response.body());
        assertNull(read(response, BrandResponse.class).rating());
    }

    @Test
    void brandCanBeReadBackByIdAndInList() {
        String token = newUserToken();
        BrandResponse created = createBrand("Acme", "US", "4.50", token);

        ApiResponse byId = get("/api/brands/" + created.id(), token);
        assertEquals(200, byId.status(), byId.body());
        assertEquals(created.id(), read(byId, BrandResponse.class).id());

        ApiResponse list = get("/api/brands", token);
        assertEquals(200, list.status(), list.body());
        assertTrue(jsonMapper.readValue(list.body(), BRAND_LIST)
                .stream()
                .anyMatch(brand -> brand.id().equals(created.id())));
    }

    @Test
    void createBrandValidatesPayload() {
        String token = newUserToken();

        assertError(post("/api/brands",
                new BrandRequest("Acme", "US", new BigDecimal("7"), null), token), 400, "Bad Request");
        assertError(post("/api/brands",
                new BrandRequest("Acme", "US", new BigDecimal("-1"), null), token), 400, "Bad Request");
        assertError(post("/api/brands",
                new BrandRequest("", "US", null, null), token), 400, "Bad Request");
        assertError(post("/api/brands",
                new BrandRequest("Acme", "", null, null), token), 400, "Bad Request");
    }

    @Test
    void createBrandRejectsDuplicateNameIgnoringCase() {
        String token = newUserToken();
        createBrand("Acme", "US", null, token);

        assertError(post("/api/brands", new BrandRequest("ACME", "DE", null, null), token), 409, "Conflict");
    }

    @Test
    void brandCanBePartiallyUpdated() {
        String token = newUserToken();
        BrandResponse brand = createBrand("Acme", "US", "4.50", token);

        ApiResponse response = patch("/api/brands/" + brand.id(),
                new BrandUpdateRequest("Acme Corp", "DE", new BigDecimal("3.25"), "Updated"), token);

        assertEquals(200, response.status(), response.body());
        BrandResponse updated = read(response, BrandResponse.class);
        assertEquals(brand.id(), updated.id());
        assertEquals("Acme Corp", updated.name());
        assertEquals("DE", updated.country());
        assertDecimal("3.25", updated.rating());
        assertEquals("Updated", updated.description());
    }

    @Test
    void brandUpdateRejectsDuplicateNameAndInvalidPayload() {
        String token = newUserToken();
        BrandResponse acme = createBrand("Acme", "US", null, token);
        createBrand("Globex", "DE", null, token);

        assertError(patch("/api/brands/" + acme.id(),
                new BrandUpdateRequest("globex", null, null, null), token), 409, "Conflict");
        assertError(patch("/api/brands/" + acme.id(),
                new BrandUpdateRequest("", null, null, null), token), 400, "Bad Request");
        assertError(patch("/api/brands/" + acme.id(),
                new BrandUpdateRequest(null, null, new BigDecimal("9"), null), token), 400, "Bad Request");
    }

    @Test
    void updatingMissingBrandReturnsNotFound() {
        String token = newUserToken();

        assertError(patch("/api/brands/999999",
                new BrandUpdateRequest("Nope", null, null, null), token), 404, "Not Found");
    }

    @Test
    void deleteBrandRemovesIt() {
        String token = newUserToken();
        BrandResponse brand = createBrand("Temporary", "US", null, token);

        ApiResponse response = delete("/api/brands/" + brand.id(), token);

        assertEquals(204, response.status(), response.body());
        assertError(get("/api/brands/" + brand.id(), token), 404, "Not Found");
    }

    @Test
    void deleteBrandStillLinkedToProductIsRejected() {
        String token = newUserToken();
        BrandResponse brand = createBrand("Linked", "US", null, token);
        createProduct("Linked product", "10.00", 1, null, brand.id(), token);

        assertError(delete("/api/brands/" + brand.id(), token), 409, "Conflict");
    }
}
