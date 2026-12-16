package com.cart.ecom_proj.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long productId,
        String name,
        String brand,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        int stockQuantity,
        boolean productAvailable,
        String imageUrl
) {
}
