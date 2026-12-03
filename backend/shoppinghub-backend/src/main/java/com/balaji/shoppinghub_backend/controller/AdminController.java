package com.balaji.shoppinghub_backend.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.balaji.shoppinghub_backend.dto.AdminStatsResponse;
import com.balaji.shoppinghub_backend.dto.UserResponse;
import com.balaji.shoppinghub_backend.service.AdminService;
import com.balaji.shoppinghub_backend.service.UserService;

/** Everything under /api/admin requires ROLE_ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final UserService userService;

    public AdminController(AdminService adminService, UserService userService) {
        this.adminService = adminService;
        this.userService = userService;
    }

    @GetMapping("/stats")
    public AdminStatsResponse stats() {
        return adminService.stats();
    }

    @GetMapping("/users")
    public List<UserResponse> users() {
        return userService.listAll();
    }
}
