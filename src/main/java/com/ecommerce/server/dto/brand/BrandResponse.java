package com.ecommerce.server.dto.brand;

import java.math.BigDecimal;

public record BrandResponse(
        Long id,
        String name,
        String country,
        BigDecimal rating,
        String description
) {}
