package com.cart.ecom_proj.controller;

import com.cart.ecom_proj.dto.CheckoutRequest;
import com.cart.ecom_proj.dto.OrderResponse;
import com.cart.ecom_proj.dto.PageResponse;
import com.cart.ecom_proj.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/orders")
@Validated
@Tag(name = "Orders", description = "Idempotent checkout and authenticated customer order history")
@SecurityRequirement(name = "bearerAuth")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/checkout")
    @Operation(summary = "Create an order idempotently using Idempotency-Key and atomic stock decrement")
    public ResponseEntity<OrderResponse> checkout(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody(required = false) CheckoutRequest request) {
        OrderService.CheckoutResult result = orderService.checkout(extractUserId(jwt), idempotencyKey, request);
        if (!result.created()) {
            return ResponseEntity.ok(result.order());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/orders/{id}")
                .buildAndExpand(result.order().id())
                .toUri();
        return ResponseEntity.created(location).body(result.order());
    }

    @GetMapping
    @Operation(summary = "List paginated orders belonging to the authenticated user")
    public ResponseEntity<PageResponse<OrderResponse>> getUserOrders(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(orderService.getUserOrders(extractUserId(jwt), page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get details of a single order belonging to the authenticated user")
    public ResponseEntity<OrderResponse> getUserOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return ResponseEntity.ok(orderService.getUserOrder(extractUserId(jwt), id));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a PENDING customer order and atomically restore product stock")
    public ResponseEntity<OrderResponse> cancelOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return ResponseEntity.ok(orderService.cancelUserOrder(extractUserId(jwt), id));
    }

    private static Long extractUserId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}
