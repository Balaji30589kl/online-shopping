package com.balaji.shoppinghub_backend.entity;

import java.util.Map;
import java.util.Set;

/**
 * Order lifecycle as a small state machine:
 *
 * <pre>
 *   PENDING --> CONFIRMED --> SHIPPED --> DELIVERED
 *      |            |
 *      +------------+--> CANCELLED   (stock is returned to inventory)
 * </pre>
 *
 * Encoding the allowed transitions here (instead of accepting any string) means an order can
 * never jump from DELIVERED back to PENDING, or be cancelled after it has shipped.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING, Set.of(CONFIRMED, CANCELLED),
            CONFIRMED, Set.of(SHIPPED, CANCELLED),
            SHIPPED, Set.of(DELIVERED),
            DELIVERED, Set.of(),
            CANCELLED, Set.of());

    public boolean canTransitionTo(OrderStatus next) {
        return ALLOWED.get(this).contains(next);
    }

    /** A customer may cancel only before the parcel has left the warehouse. */
    public boolean isCancellable() {
        return canTransitionTo(CANCELLED);
    }
}
