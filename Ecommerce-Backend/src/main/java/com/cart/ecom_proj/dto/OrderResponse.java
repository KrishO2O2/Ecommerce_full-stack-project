package com.cart.ecom_proj.dto;

import com.cart.ecom_proj.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        Long userId,
        String customerEmail,
        String customerName,
        OrderStatus status,
        BigDecimal totalAmount,
        int totalItems,
        String idempotencyKey,
        List<OrderItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
}
