package com.balaji.shoppinghub_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One sold line of one of the seller's products. */
public record SellerSaleResponse(
        Long orderId,
        LocalDateTime orderDate,
        String status,
        Long productId,
        String productName,
        Integer quantity,
        BigDecimal price,
        BigDecimal subtotal) {
}
