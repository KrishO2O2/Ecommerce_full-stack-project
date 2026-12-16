package com.cart.ecom_proj.dto;

import com.cart.ecom_proj.model.Role;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        Role role
) {
}
