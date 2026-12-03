package com.balaji.shoppinghub_backend.dto;

/** Returned after a successful login. The client sends {@code token} back as "Authorization: Bearer ...". */
public record AuthResponse(
        String token,
        Long userId,
        String username,
        String role,
        long expiresInMs) {
}
