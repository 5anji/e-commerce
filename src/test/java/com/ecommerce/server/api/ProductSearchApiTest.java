package com.ecommerce.server.api;

import com.ecommerce.server.dto.brand.BrandResponse;
import com.ecommerce.server.dto.category.CategoryResponse;
import com.ecommerce.server.dto.product.ProductResponse;
import com.ecommerce.server.dto.product.ProductSearchRequest;
import com.ecommerce.server.support.ApiResponse;
import com.ecommerce.server.support.ApiTestSupport;

import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductSearchApiTest extends ApiTestSupport {

    private static final TypeReference<List<ProductResponse>> PRODUCT_LIST = new TypeReference<>() {};

    private record Catalog(
            long electronics,
            long books,
            long acme,
            long globex,
            ProductResponse laptop,
            ProductResponse novel,
            ProductResponse phone,
            ProductResponse notebook
    ) {
    }

    private Catalog seedCatalog(String token) {
        CategoryResponse electronics = createCategory("Electronics", token);
        CategoryResponse books = createCategory("Books", token);
        BrandResponse acme = createBrand("Acme", "US", "4.50", token);
        BrandResponse globex = createBrand("Globex", "DE", "3.50", token);

        ProductResponse laptop = createProduct("Laptop", "1000.00", 5, electronics.id(), acme.id(), token);
        ProductResponse novel = createProduct("Novel", "15.00", 100, books.id(), globex.id(), token);
        ProductResponse phone = createProduct("Phone", "500.00", 0, electronics.id(), globex.id(), token);
        ProductResponse notebook = createProduct("Notebook", "300.00", 20, books.id(), acme.id(), token);

        return new Catalog(
                electronics.id(),
                books.id(),
                acme.id(),
                globex.id(),
                laptop,
                novel,
                phone,
                notebook
        );
    }

    private Set<Long> searchIds(String token, ProductSearchRequest request) {
        ApiResponse response = post("/api/products/search", request, token);
        assertEquals(200, response.status(), response.body());

        return jsonMapper.readValue(response.body(), PRODUCT_LIST)
                .stream()
                .map(ProductResponse::id)
                .collect(Collectors.toSet());
    }

    private static Set<Long> ids(ProductResponse... products) {
        return java.util.Arrays.stream(products)
                .map(ProductResponse::id)
                .collect(Collectors.toSet());
    }

    @Test
    void emptyFilterReturnsEveryProduct() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);

        assertEquals(
                ids(catalog.laptop(), catalog.novel(), catalog.phone(), catalog.notebook()),
                searchIds(token, new ProductSearchRequest(null, null, null, null, null, null))
        );
    }

    @Test
    void filtersByCategory() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);

        assertEquals(
                ids(catalog.laptop(), catalog.phone()),
                searchIds(token, new ProductSearchRequest(null, null, null, null, catalog.electronics(), null))
        );
    }

    @Test
    void filtersByBrand() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);

        assertEquals(
                ids(catalog.laptop(), catalog.notebook()),
                searchIds(token, new ProductSearchRequest(null, null, null, null, null, catalog.acme()))
        );
    }

    @Test
    void filtersByPriceRange() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);

        assertEquals(
                ids(catalog.phone(), catalog.notebook()),
                searchIds(token, new ProductSearchRequest(
                        new BigDecimal("100.00"), new BigDecimal("600.00"), null, null, null, null))
        );

        assertEquals(
                ids(catalog.novel()),
                searchIds(token, new ProductSearchRequest(null, new BigDecimal("100.00"), null, null, null, null))
        );
    }

    @Test
    void filtersByStockRange() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);

        assertEquals(
                ids(catalog.novel(), catalog.notebook()),
                searchIds(token, new ProductSearchRequest(null, null, 10, 100, null, null))
        );

        assertEquals(
                ids(catalog.phone()),
                searchIds(token, new ProductSearchRequest(null, null, null, 0, null, null))
        );
    }

    @Test
    void combinesAllFiltersWithAndSemantics() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);

        assertEquals(
                ids(catalog.phone()),
                searchIds(token, new ProductSearchRequest(
                        new BigDecimal("100.00"),
                        new BigDecimal("600.00"),
                        0,
                        10,
                        catalog.electronics(),
                        catalog.globex()
                ))
        );
    }

    @Test
    void searchResultsIncludeCategoryAndBrandNames() {
        String token = newUserToken();
        seedCatalog(token);

        ApiResponse response = post("/api/products/search",
                new ProductSearchRequest(null, null, null, null, null, null), token);

        assertEquals(200, response.status(), response.body());

        ProductResponse laptop = jsonMapper.readValue(response.body(), PRODUCT_LIST)
                .stream()
                .filter(product -> product.name().equals("Laptop"))
                .findFirst()
                .orElseThrow();

        assertEquals("Electronics", laptop.categoryName());
        assertEquals("Acme", laptop.brandName());
        assertDecimal("1000.00", laptop.price());
        assertEquals(5, laptop.stock());
    }

    @Test
    void unknownCategoryOrBrandReturnsEmptyList() {
        String token = newUserToken();
        seedCatalog(token);

        assertTrue(searchIds(token, new ProductSearchRequest(null, null, null, null, 999999L, null)).isEmpty());
        assertTrue(searchIds(token, new ProductSearchRequest(null, null, null, null, null, 999999L)).isEmpty());
    }

    @Test
    void rejectsInvertedRanges() {
        String token = newUserToken();
        seedCatalog(token);

        assertError(post("/api/products/search",
                new ProductSearchRequest(new BigDecimal("10.00"), new BigDecimal("5.00"), null, null, null, null), token),
                400, "Bad Request");
        assertError(post("/api/products/search",
                new ProductSearchRequest(null, null, 5, 2, null, null), token),
                400, "Bad Request");
    }

    @Test
    void rejectsNegativeFilters() {
        String token = newUserToken();
        seedCatalog(token);

        assertError(post("/api/products/search",
                new ProductSearchRequest(new BigDecimal("-1.00"), null, null, null, null, null), token),
                400, "Bad Request");
        assertError(post("/api/products/search",
                new ProductSearchRequest(null, null, -1, null, null, null), token),
                400, "Bad Request");
    }

    @Test
    void identicalRequestsAreServedConsistently() {
        String token = newUserToken();
        Catalog catalog = seedCatalog(token);
        ProductSearchRequest request = new ProductSearchRequest(null, null, null, null, null, catalog.globex());

        Set<Long> first = searchIds(token, request);
        Set<Long> second = searchIds(token, request);

        assertEquals(first, second);
        assertEquals(ids(catalog.novel(), catalog.phone()), first);
    }

    @Test
    void searchRequiresAuthentication() {
        assertError(post("/api/products/search",
                new ProductSearchRequest(null, null, null, null, null, null)), 403, "Forbidden");
    }
}
