package com.balaji.shoppinghub_backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.balaji.shoppinghub_backend.dto.AddToCartRequest;
import com.balaji.shoppinghub_backend.dto.CartResponse;
import com.balaji.shoppinghub_backend.dto.UpdateQuantityRequest;
import com.balaji.shoppinghub_backend.security.AuthUser;
import com.balaji.shoppinghub_backend.service.CartService;

import jakarta.validation.Valid;

/**
 * Customer cart (ROLE_USER only, enforced in SecurityConfig).
 * Note there is no userId anywhere in these URLs: the cart always belongs to the token's owner.
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal AuthUser me) {
        return cartService.getCart(me.id());
    }

    @PostMapping("/items")
    public CartResponse add(@Valid @RequestBody AddToCartRequest request, @AuthenticationPrincipal AuthUser me) {
        return cartService.addItem(me.id(), request);
    }

    @PutMapping("/items/{itemId}")
    public CartResponse updateQuantity(@PathVariable Long itemId, @Valid @RequestBody UpdateQuantityRequest request,
                                       @AuthenticationPrincipal AuthUser me) {
        return cartService.updateQuantity(me.id(), itemId, request.quantity());
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse remove(@PathVariable Long itemId, @AuthenticationPrincipal AuthUser me) {
        return cartService.removeItem(me.id(), itemId);
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@AuthenticationPrincipal AuthUser me) {
        cartService.clear(me.id());
        return ResponseEntity.noContent().build();
    }
}
