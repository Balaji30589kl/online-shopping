package com.balaji.shoppinghub_backend.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.balaji.shoppinghub_backend.dto.ProductRequest;
import com.balaji.shoppinghub_backend.entity.Product;
import com.balaji.shoppinghub_backend.exception.ApiException;
import com.balaji.shoppinghub_backend.repository.CartItemRepository;
import com.balaji.shoppinghub_backend.repository.ProductRepository;
import com.balaji.shoppinghub_backend.security.AuthUser;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;

    public ProductService(ProductRepository productRepository, CartItemRepository cartItemRepository) {
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
    }

    /** Public catalogue with optional category filter and case-insensitive text search. */
    @Transactional(readOnly = true)
    public List<Product> listActive(String category, String search) {
        List<Product> products = StringUtils.hasText(category)
                ? productRepository.findByActiveTrueAndCategoryIgnoreCaseOrderByIdDesc(category.trim())
                : productRepository.findByActiveTrueOrderByIdDesc();
        if (!StringUtils.hasText(search)) {
            return products;
        }
        String q = search.trim().toLowerCase(Locale.ROOT);
        return products.stream()
                .filter(p -> p.getName().toLowerCase(Locale.ROOT).contains(q)
                        || (p.getDescription() != null && p.getDescription().toLowerCase(Locale.ROOT).contains(q)))
                .toList();
    }

    @Transactional(readOnly = true)
    public Product getActive(Long id) {
        return productRepository.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
    }

    @Transactional(readOnly = true)
    public List<Product> listBySeller(Long sellerId) {
        return productRepository.findBySellerIdAndActiveTrueOrderByIdDesc(sellerId);
    }

    @Transactional
    public Product create(ProductRequest req, AuthUser me) {
        Product product = new Product();
        apply(product, req);
        product.setSellerId(me.id());
        return productRepository.save(product);
    }

    @Transactional
    public Product update(Long id, ProductRequest req, AuthUser me) {
        Product product = loadOwned(id, me);
        apply(product, req);
        return product; // managed entity: changes are flushed automatically at commit (dirty checking)
    }

    /**
     * Soft delete: the row stays (order history still points at it) but it disappears from the
     * catalogue and from every customer's cart.
     */
    @Transactional
    public void delete(Long id, AuthUser me) {
        Product product = loadOwned(id, me);
        product.setActive(false);
        cartItemRepository.deleteAllByProductId(product.getId());
    }

    /** Sellers may only touch their own listings; admins may moderate any listing. */
    private Product loadOwned(Long id, AuthUser me) {
        Product product = getActive(id);
        if (!me.isAdmin() && !product.getSellerId().equals(me.id())) {
            throw ApiException.forbidden("You can only modify your own products");
        }
        return product;
    }

    private void apply(Product product, ProductRequest req) {
        product.setName(req.name().trim());
        product.setDescription(req.description());
        product.setPrice(req.price());
        product.setStock(req.stock());
        product.setCategory(req.category().trim());
        product.setImageUrl(StringUtils.hasText(req.imageUrl()) ? req.imageUrl().trim() : null);
    }
}
