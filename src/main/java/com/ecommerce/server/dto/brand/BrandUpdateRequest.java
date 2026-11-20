package com.ecommerce.server.dto.brand;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update payload for PATCH requests.
 * Fields left out (null) are not changed.
 */
public record BrandUpdateRequest(
        @Size(min = 1, max = 100, message = "Name must contain between 1 and 100 characters")
        String name,

        @Size(min = 1, max = 100, message = "Country must contain between 1 and 100 characters")
        String country,

        @DecimalMin(value = "0.00", message = "Rating must be zero or greater")
        @DecimalMax(value = "5.00", message = "Rating must be at most 5")
        @Digits(integer = 1, fraction = 2, message = "Rating must have at most 1 digit and 2 decimals")
        BigDecimal rating,

        String description
) {}
