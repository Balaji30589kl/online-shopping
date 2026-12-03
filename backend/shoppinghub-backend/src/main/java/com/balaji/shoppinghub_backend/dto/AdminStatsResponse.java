package com.balaji.shoppinghub_backend.dto;

import java.math.BigDecimal;
import java.util.Map;

public record AdminStatsResponse(
        long totalUsers,
        long customers,
        long sellers,
        long activeProducts,
        long totalOrders,
        BigDecimal totalRevenue,
        Map<String, Long> ordersByStatus) {
}
