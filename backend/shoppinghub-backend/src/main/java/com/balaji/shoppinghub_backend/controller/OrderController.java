package com.balaji.shoppinghub_backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.balaji.shoppinghub_backend.dto.OrderResponse;
import com.balaji.shoppinghub_backend.dto.PlaceOrderRequest;
import com.balaji.shoppinghub_backend.dto.SellerSaleResponse;
import com.balaji.shoppinghub_backend.dto.UpdateOrderStatusRequest;
import com.balaji.shoppinghub_backend.security.AuthUser;
import com.balaji.shoppinghub_backend.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** Checkout: turns the caller's cart into an order. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('USER')")
    public OrderResponse place(@Valid @RequestBody PlaceOrderRequest request, @AuthenticationPrincipal AuthUser me) {
        return orderService.placeOrder(me.id(), request.shippingAddress());
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('USER')")
    public List<OrderResponse> myOrders(@AuthenticationPrincipal AuthUser me) {
        return orderService.listForUser(me.id());
    }

    /** Seller's sales: order lines that contain the caller's products. */
    @GetMapping("/sales")
    @PreAuthorize("hasRole('SELLER')")
    public List<SellerSaleResponse> sales(@AuthenticationPrincipal AuthUser me) {
        return orderService.salesForSeller(me.id());
    }

    /** Owner or admin. */
    @GetMapping("/{id:\\d+}")
    public OrderResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        return orderService.getOrder(id, me);
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public OrderResponse cancel(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        return orderService.cancel(id, me);
    }

    /** All orders on the platform. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<OrderResponse> all() {
        return orderService.listAll();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateOrderStatusRequest request) {
        return orderService.updateStatus(id, request.status());
    }
}
