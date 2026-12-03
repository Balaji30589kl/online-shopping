package com.balaji.shoppinghub_backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.balaji.shoppinghub_backend.dto.ProductRequest;
import com.balaji.shoppinghub_backend.entity.Product;
import com.balaji.shoppinghub_backend.security.AuthUser;
import com.balaji.shoppinghub_backend.service.ProductService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** Public. Optional filters: ?category=Electronics&amp;search=phone */
    @GetMapping
    public List<Product> list(@RequestParam(required = false) String category,
                              @RequestParam(required = false) String search) {
        return productService.listActive(category, search);
    }

    /** Public. */
    @GetMapping("/{id:\\d+}")
    public Product get(@PathVariable Long id) {
        return productService.getActive(id);
    }

    /** The calling seller's own listings. */
    @GetMapping("/mine")
    @PreAuthorize("hasRole('SELLER')")
    public List<Product> mine(@AuthenticationPrincipal AuthUser me) {
        return productService.listBySeller(me.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SELLER')")
    public Product create(@Valid @RequestBody ProductRequest request, @AuthenticationPrincipal AuthUser me) {
        return productService.create(request, me);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public Product update(@PathVariable Long id, @Valid @RequestBody ProductRequest request,
                          @AuthenticationPrincipal AuthUser me) {
        return productService.update(id, request, me);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        productService.delete(id, me);
        return ResponseEntity.noContent().build();
    }
}
