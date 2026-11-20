package com.ecommerce.server.dto.product;

import jakarta.validation.constraints.NotNull;

public record BrandLinkRequest(
        @NotNull(message = "Brand id is required")
        Long brandId
) {}
