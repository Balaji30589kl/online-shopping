package com.balaji.shoppinghub_backend.dto;

import com.balaji.shoppinghub_backend.entity.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Role is optional (defaults to USER). ADMIN is rejected in the service layer. */
public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50)
        @Pattern(regexp = "^[A-Za-z0-9_.]+$", message = "may contain only letters, digits, '_' and '.'")
        String username,

        @NotBlank @Email @Size(max = 100)
        String email,

        @NotBlank @Size(min = 6, max = 100)
        String password,

        Role role) {
}
