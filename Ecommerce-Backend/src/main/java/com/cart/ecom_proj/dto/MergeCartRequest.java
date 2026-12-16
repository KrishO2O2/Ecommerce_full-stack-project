package com.cart.ecom_proj.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record MergeCartRequest(
        @NotNull(message = "items must not be null")
        List<@Valid CartItemRequest> items
) {
}
