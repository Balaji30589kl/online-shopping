package com.balaji.shoppinghub_backend.security;

import com.balaji.shoppinghub_backend.entity.Role;

/**
 * The authenticated caller, rebuilt from the JWT on every request and stored in the
 * SecurityContext. Controllers receive it with {@code @AuthenticationPrincipal AuthUser me},
 * so "who is calling" always comes from the verified token - never from the request body or URL.
 */
public record AuthUser(Long id, String username, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
