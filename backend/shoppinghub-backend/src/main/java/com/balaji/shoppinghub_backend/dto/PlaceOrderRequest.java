package com.balaji.shoppinghub_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlaceOrderRequest(@NotBlank @Size(min = 5, max = 500) String shippingAddress) {
}
