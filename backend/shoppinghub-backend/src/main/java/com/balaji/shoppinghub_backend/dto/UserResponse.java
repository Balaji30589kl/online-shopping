package com.balaji.shoppinghub_backend.dto;

import java.time.LocalDateTime;

import com.balaji.shoppinghub_backend.entity.User;

/** Public view of a user - deliberately has no password field. */
public record UserResponse(Long id, String username, String email, String role, LocalDateTime createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getRole().name(), user.getCreatedAt());
    }
}
