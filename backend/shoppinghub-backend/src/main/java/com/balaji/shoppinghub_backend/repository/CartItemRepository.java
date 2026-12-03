package com.balaji.shoppinghub_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.balaji.shoppinghub_backend.entity.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUserIdOrderByIdAsc(Long userId);

    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

    /** Ownership-aware lookup: a user can only ever load their own cart lines. */
    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("delete from CartItem c where c.userId = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);

    /** When a product is removed from sale it is also removed from every cart. */
    @Modifying
    @Query("delete from CartItem c where c.productId = :productId")
    void deleteAllByProductId(@Param("productId") Long productId);
}
