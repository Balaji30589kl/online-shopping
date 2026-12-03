package com.balaji.shoppinghub_backend.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.balaji.shoppinghub_backend.dto.AddToCartRequest;
import com.balaji.shoppinghub_backend.dto.CartItemResponse;
import com.balaji.shoppinghub_backend.dto.CartResponse;
import com.balaji.shoppinghub_backend.entity.CartItem;
import com.balaji.shoppinghub_backend.entity.Product;
import com.balaji.shoppinghub_backend.exception.ApiException;
import com.balaji.shoppinghub_backend.repository.CartItemRepository;
import com.balaji.shoppinghub_backend.repository.ProductRepository;

/**
 * Every method takes the user id from the JWT (see controller), and every lookup is scoped by it,
 * so one customer can never read or modify another customer's cart.
 */
@Service
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;

    public CartService(CartItemRepository cartItemRepository, ProductRepository productRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {
        List<CartItem> items = cartItemRepository.findByUserIdOrderByIdAsc(userId);
        // One query for all products instead of one per cart line.
        Map<Long, Product> products = productRepository
                .findAllById(items.stream().map(CartItem::getProductId).toList())
                .stream().collect(Collectors.toMap(Product::getId, Function.identity()));

        List<CartItemResponse> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : items) {
            Product p = products.get(item.getProductId());
            if (p == null || !p.isActive()) {
                continue;
            }
            BigDecimal subtotal = p.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            total = total.add(subtotal);
            lines.add(new CartItemResponse(item.getId(), p.getId(), p.getName(), p.getDescription(),
                    p.getImageUrl(), p.getPrice(), item.getQuantity(), p.getStock(), subtotal));
        }
        return new CartResponse(lines, lines.size(), total);
    }

    /** Adds a product, or increases its quantity if it is already in the cart. */
    @Transactional
    public CartResponse addItem(Long userId, AddToCartRequest req) {
        Product product = productRepository.findById(req.productId())
                .filter(Product::isActive)
                .orElseThrow(() -> ApiException.notFound("Product not found"));

        CartItem item = cartItemRepository.findByUserIdAndProductId(userId, product.getId())
                .orElseGet(() -> new CartItem(userId, product.getId(), 0));
        int newQuantity = item.getQuantity() + req.quantity();
        ensureStock(product, newQuantity);
        item.setQuantity(newQuantity);
        cartItemRepository.save(item);
        return getCart(userId);
    }

    @Transactional
    public CartResponse updateQuantity(Long userId, Long itemId, int quantity) {
        CartItem item = findOwned(userId, itemId);
        Product product = productRepository.findById(item.getProductId())
                .filter(Product::isActive)
                .orElseThrow(() -> ApiException.notFound("Product is no longer available"));
        ensureStock(product, quantity);
        item.setQuantity(quantity);
        return getCart(userId);
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        cartItemRepository.delete(findOwned(userId, itemId));
        return getCart(userId);
    }

    @Transactional
    public void clear(Long userId) {
        cartItemRepository.deleteAllByUserId(userId);
    }

    private CartItem findOwned(Long userId, Long itemId) {
        return cartItemRepository.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> ApiException.notFound("Cart item not found"));
    }

    private void ensureStock(Product product, int requested) {
        if (requested > product.getStock()) {
            throw ApiException.badRequest(product.getStock() == 0
                    ? product.getName() + " is out of stock"
                    : "Only " + product.getStock() + " unit(s) of " + product.getName() + " available");
        }
    }
}
