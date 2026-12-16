package com.cart.ecom_proj.model;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

public enum OrderStatus {
    PENDING,
    PAID,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(PENDING, Set.of(PAID, CANCELLED));
        ALLOWED_TRANSITIONS.put(PAID, Set.of(SHIPPED, CANCELLED));
        ALLOWED_TRANSITIONS.put(SHIPPED, Set.of(DELIVERED));
        ALLOWED_TRANSITIONS.put(DELIVERED, Set.of());
        ALLOWED_TRANSITIONS.put(CANCELLED, Set.of());
    }

    public boolean canTransitionTo(OrderStatus next) {
        return next != null && ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(next);
    }

    public Set<OrderStatus> allowedNextStatuses() {
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of());
    }
}
