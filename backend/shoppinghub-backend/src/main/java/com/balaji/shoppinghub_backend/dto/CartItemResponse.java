package com.balaji.shoppinghub_backend.dto;

import java.math.BigDecimal;

/** A cart line already joined with its product, so the UI needs one request instead of N+1. */
public record CartItemResponse(
        Long id,
        Long productId,
        String name,
        String description,
        String imageUrl,
        BigDecimal price,
        Integer quantity,
        Integer stock,
        BigDecimal subtotal) {
}
