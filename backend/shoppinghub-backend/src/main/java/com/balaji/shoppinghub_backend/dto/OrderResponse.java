package com.balaji.shoppinghub_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        Long userId,
        String username,
        BigDecimal totalAmount,
        String status,
        boolean cancellable,
        LocalDateTime orderDate,
        String shippingAddress,
        List<OrderItemResponse> items) {
}
