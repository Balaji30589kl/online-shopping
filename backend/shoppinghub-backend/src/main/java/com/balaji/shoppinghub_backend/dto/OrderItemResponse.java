package com.balaji.shoppinghub_backend.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long productId,
        String name,
        String imageUrl,
        Integer quantity,
        BigDecimal price,
        BigDecimal subtotal) {
}
