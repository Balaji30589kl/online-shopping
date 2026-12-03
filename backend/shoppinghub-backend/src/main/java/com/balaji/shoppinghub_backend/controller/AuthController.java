package com.balaji.shoppinghub_backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.balaji.shoppinghub_backend.dto.AuthResponse;
import com.balaji.shoppinghub_backend.dto.LoginRequest;
import com.balaji.shoppinghub_backend.dto.RegisterRequest;
import com.balaji.shoppinghub_backend.dto.UserResponse;
import com.balaji.shoppinghub_backend.service.UserService;

import jakarta.validation.Valid;

/** Public endpoints: no token required. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }
}
