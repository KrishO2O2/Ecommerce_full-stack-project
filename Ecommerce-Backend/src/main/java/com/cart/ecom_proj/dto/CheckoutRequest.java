package com.cart.ecom_proj.dto;

import jakarta.validation.Valid;

import java.util.List;

public record CheckoutRequest(
        List<@Valid CartItemRequest> items
) {
}
