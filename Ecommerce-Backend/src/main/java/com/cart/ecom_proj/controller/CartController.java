package com.cart.ecom_proj.controller;

import com.cart.ecom_proj.dto.CartItemRequest;
import com.cart.ecom_proj.dto.CartResponse;
import com.cart.ecom_proj.dto.MergeCartRequest;
import com.cart.ecom_proj.dto.UpdateCartItemRequest;
import com.cart.ecom_proj.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "Cart", description = "Authenticated persistent shopping cart operations and guest cart merge")
@SecurityRequirement(name = "bearerAuth")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(summary = "Get the authenticated user's cart with server-computed totals")
    public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(cartService.getCart(extractUserId(jwt)));
    }

    @PostMapping("/items")
    @Operation(summary = "Add a product item to the authenticated user's cart")
    public ResponseEntity<CartResponse> addItem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.ok(cartService.addItem(extractUserId(jwt), request));
    }

    @PatchMapping("/items/{productId}")
    @Operation(summary = "Update the quantity of an item in the authenticated user's cart")
    public ResponseEntity<CartResponse> updateItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long productId,
            @Valid @RequestBody UpdateCartItemRequest request) {
        return ResponseEntity.ok(cartService.updateItemQuantity(extractUserId(jwt), productId, request.quantity()));
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove a product item from the authenticated user's cart")
    public ResponseEntity<CartResponse> removeItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long productId) {
        return ResponseEntity.ok(cartService.removeItem(extractUserId(jwt), productId));
    }

    @DeleteMapping
    @Operation(summary = "Clear all items from the authenticated user's cart")
    public ResponseEntity<Void> clearCart(@AuthenticationPrincipal Jwt jwt) {
        cartService.clearCart(extractUserId(jwt));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/merge")
    @Operation(summary = "Merge guest localStorage cart items into the authenticated user's server cart")
    public ResponseEntity<CartResponse> mergeCart(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MergeCartRequest request) {
        return ResponseEntity.ok(cartService.mergeGuestCart(extractUserId(jwt), request));
    }

    private static Long extractUserId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}
