package com.ecommerce.server.api;

import com.ecommerce.server.dto.brand.BrandResponse;
import com.ecommerce.server.dto.category.CategoryResponse;
import com.ecommerce.server.dto.product.BrandLinkRequest;
import com.ecommerce.server.dto.product.CategoryLinkRequest;
import com.ecommerce.server.dto.product.ProductRequest;
import com.ecommerce.server.dto.product.ProductResponse;
import com.ecommerce.server.dto.product.ProductUpdateRequest;
import com.ecommerce.server.support.ApiResponse;
import com.ecommerce.server.support.ApiTestSupport;

import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductCrudApiTest extends ApiTestSupport {

    private static final TypeReference<List<ProductResponse>> PRODUCT_LIST = new TypeReference<>() {};

    @Test
    void createProductReturnsCreatedEntity() {
        String token = newUserToken();
        CategoryResponse category = createCategory("Electronics", token);
        BrandResponse brand = createBrand("Acme", "US", "4.50", token);

        ApiResponse response = post("/api/products", new ProductRequest(
                "Laptop",
                "A fast laptop",
                new BigDecimal("999.99"),
                10,
                category.id(),
                brand.id()
        ), token);

        assertEquals(201, response.status(), response.body());

        ProductResponse product = read(response, ProductResponse.class);
        assertNotNull(product.id());
        assertEquals("Laptop", product.name());
        assertEquals("A fast laptop", product.description());
        assertDecimal("999.99", product.price());
        assertEquals(10, product.stock());
        assertEquals(category.id(), product.categoryId());
        assertEquals("Electronics", product.categoryName());
        assertEquals(brand.id(), product.brandId());
        assertEquals("Acme", product.brandName());
        assertNotNull(product.createdAt());
    }

    @Test
    void createProductDefaultsStockAndAllowsMissingRelations() {
        String token = newUserToken();

        ApiResponse response = post("/api/products",
                new ProductRequest("Solo", null, new BigDecimal("5.00"), null, null, null), token);

        assertEquals(201, response.status(), response.body());

        ProductResponse product = read(response, ProductResponse.class);
        assertEquals(0, product.stock());
        assertNull(product.categoryId());
        assertNull(product.categoryName());
        assertNull(product.brandId());
        assertNull(product.brandName());
    }

    @Test
    void createProductValidatesPayload() {
        String token = newUserToken();

        assertError(post("/api/products",
                new ProductRequest(null, null, new BigDecimal("5.00"), 1, null, null), token), 400, "Bad Request");
        assertError(post("/api/products",
                new ProductRequest("Blank price", null, null, 1, null, null), token), 400, "Bad Request");
        assertError(post("/api/products",
                new ProductRequest("Negative", null, new BigDecimal("-1.00"), 1, null, null), token), 400, "Bad Request");
        assertError(post("/api/products",
                new ProductRequest("Negative stock", null, new BigDecimal("1.00"), -1, null, null), token), 400, "Bad Request");
    }

    @Test
    void createProductRejectsUnknownCategoryOrBrand() {
        String token = newUserToken();

        assertError(post("/api/products",
                new ProductRequest("Ghost category", null, new BigDecimal("1.00"), 1, 999999L, null), token),
                404, "Not Found");
        assertError(post("/api/products",
                new ProductRequest("Ghost brand", null, new BigDecimal("1.00"), 1, null, 999999L), token),
                404, "Not Found");
    }

    @Test
    void createProductRejectsDuplicateNameIgnoringCase() {
        String token = newUserToken();
        createProduct("Laptop", "1000.00", 5, null, null, token);

        ApiResponse response = post("/api/products",
                new ProductRequest("LAPTOP", null, new BigDecimal("1.00"), 1, null, null), token);

        assertError(response, 409, "Conflict");
    }

    @Test
    void productsCanBeReadBackByIdAndListed() {
        String token = newUserToken();
        ProductResponse first = createProduct("Laptop", "1000.00", 5, null, null, token);
        ProductResponse second = createProduct("Phone", "500.00", 3, null, null, token);

        ApiResponse byId = get("/api/products/" + first.id(), token);
        assertEquals(200, byId.status(), byId.body());
        assertEquals(first.id(), read(byId, ProductResponse.class).id());

        ApiResponse list = get("/api/products", token);
        assertEquals(200, list.status(), list.body());
        assertEquals(Set.of(first.id(), second.id()),
                jsonMapper.readValue(list.body(), PRODUCT_LIST)
                        .stream()
                        .map(ProductResponse::id)
                        .collect(Collectors.toSet()));
    }

    @Test
    void updatingMissingProductReturnsNotFound() {
        String token = newUserToken();

        assertEquals(404, get("/api/products/999999", token).status());
        assertError(patch("/api/products/999999",
                new ProductUpdateRequest(null, null, new BigDecimal("1.00"), null, null, null), token),
                404, "Not Found");
    }

    @Test
    void patchUpdatesOnlyProvidedFields() {
        String token = newUserToken();
        CategoryResponse category = createCategory("Electronics", token);
        BrandResponse brand = createBrand("Acme", "US", null, token);
        ProductResponse product = createProduct("Laptop", "1000.00", 5, category.id(), brand.id(), token);

        ApiResponse response = patch("/api/products/" + product.id(), new ProductUpdateRequest(
                "Laptop Pro",
                "Updated description",
                new BigDecimal("1234.56"),
                8,
                null,
                null
        ), token);

        assertEquals(200, response.status(), response.body());

        ProductResponse updated = read(response, ProductResponse.class);
        assertEquals(product.id(), updated.id());
        assertEquals("Laptop Pro", updated.name());
        assertEquals("Updated description", updated.description());
        assertDecimal("1234.56", updated.price());
        assertEquals(8, updated.stock());
        assertEquals(category.id(), updated.categoryId());
        assertEquals(brand.id(), updated.brandId());
    }

    @Test
    void patchValidatesPayloadAndUniqueness() {
        String token = newUserToken();
        ProductResponse laptop = createProduct("Laptop", "1000.00", 5, null, null, token);
        createProduct("Phone", "500.00", 3, null, null, token);

        assertError(patch("/api/products/" + laptop.id(),
                new ProductUpdateRequest("PHONE", null, null, null, null, null), token), 409, "Conflict");
        assertError(patch("/api/products/" + laptop.id(),
                new ProductUpdateRequest("   ", null, null, null, null, null), token), 400, "Bad Request");
        assertError(patch("/api/products/" + laptop.id(),
                new ProductUpdateRequest(null, null, new BigDecimal("-1.00"), null, null, null), token), 400, "Bad Request");
        assertError(patch("/api/products/" + laptop.id(),
                new ProductUpdateRequest(null, null, null, null, 999999L, null), token), 404, "Not Found");
    }

    @Test
    void linkAndUnlinkCategory() {
        String token = newUserToken();
        CategoryResponse category = createCategory("Electronics", token);
        ProductResponse product = createProduct("Laptop", "1000.00", 5, null, null, token);

        ApiResponse linked = put("/api/products/" + product.id() + "/category",
                new CategoryLinkRequest(category.id()), token);
        assertEquals(200, linked.status(), linked.body());

        ProductResponse afterLink = read(linked, ProductResponse.class);
        assertEquals(category.id(), afterLink.categoryId());
        assertEquals("Electronics", afterLink.categoryName());

        ApiResponse unlinked = delete("/api/products/" + product.id() + "/category", token);
        assertEquals(200, unlinked.status(), unlinked.body());

        ProductResponse afterUnlink = read(unlinked, ProductResponse.class);
        assertNull(afterUnlink.categoryId());
        assertNull(afterUnlink.categoryName());
    }

    @Test
    void linkAndUnlinkBrand() {
        String token = newUserToken();
        BrandResponse brand = createBrand("Acme", "US", null, token);
        ProductResponse product = createProduct("Laptop", "1000.00", 5, null, null, token);

        ApiResponse linked = put("/api/products/" + product.id() + "/brand",
                new BrandLinkRequest(brand.id()), token);
        assertEquals(200, linked.status(), linked.body());

        ProductResponse afterLink = read(linked, ProductResponse.class);
        assertEquals(brand.id(), afterLink.brandId());
        assertEquals("Acme", afterLink.brandName());

        ApiResponse unlinked = delete("/api/products/" + product.id() + "/brand", token);
        assertEquals(200, unlinked.status(), unlinked.body());

        ProductResponse afterUnlink = read(unlinked, ProductResponse.class);
        assertNull(afterUnlink.brandId());
        assertNull(afterUnlink.brandName());
    }

    @Test
    void linkingValidatesTargets() {
        String token = newUserToken();
        ProductResponse product = createProduct("Laptop", "1000.00", 5, null, null, token);

        assertError(put("/api/products/" + product.id() + "/category",
                new CategoryLinkRequest(999999L), token), 404, "Not Found");
        assertError(put("/api/products/" + product.id() + "/brand",
                new BrandLinkRequest(999999L), token), 404, "Not Found");
        assertError(put("/api/products/" + product.id() + "/category",
                new CategoryLinkRequest(null), token), 400, "Bad Request");
        assertError(put("/api/products/" + product.id() + "/brand",
                new BrandLinkRequest(null), token), 400, "Bad Request");
        assertError(put("/api/products/999999/category",
                new CategoryLinkRequest(1L), token), 404, "Not Found");
    }

    @Test
    void deleteProductRemovesIt() {
        String token = newUserToken();
        ProductResponse product = createProduct("Laptop", "1000.00", 5, null, null, token);

        ApiResponse response = delete("/api/products/" + product.id(), token);

        assertEquals(204, response.status(), response.body());
        assertError(get("/api/products/" + product.id(), token), 404, "Not Found");
        assertError(delete("/api/products/" + product.id(), token), 404, "Not Found");
    }

    @Test
    void deletingMissingProductReturnsNotFound() {
        String token = newUserToken();

        assertError(delete("/api/products/999999", token), 404, "Not Found");
        assertTrue(get("/api/products", token).status() == 200);
    }
}
