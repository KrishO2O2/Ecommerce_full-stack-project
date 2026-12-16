package com.cart.ecom_proj.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ProductResponse(
        Long id,
        String name,
        String description,
        String brand,
        BigDecimal price,
        String category,
        LocalDate releaseDate,
        boolean productAvailable,
        int stockQuantity,
        String imageName,
        String imageUrl,
        Instant createdAt,
        Instant updatedAt
) {
}
