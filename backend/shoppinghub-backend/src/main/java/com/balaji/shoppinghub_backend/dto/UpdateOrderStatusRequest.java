package com.balaji.shoppinghub_backend.dto;

import com.balaji.shoppinghub_backend.entity.OrderStatus;

import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(@NotNull OrderStatus status) {
}
