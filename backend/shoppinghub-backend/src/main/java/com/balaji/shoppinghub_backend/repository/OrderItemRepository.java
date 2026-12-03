package com.balaji.shoppinghub_backend.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.balaji.shoppinghub_backend.entity.OrderItem;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderId(Long orderId);

    /** Loads the items of many orders in ONE query (avoids the N+1 query problem). */
    List<OrderItem> findByOrderIdIn(Collection<Long> orderIds);

    /** Every order line for products owned by the given seller (JPQL join on product id). */
    @Query("select i from OrderItem i, Product p where i.productId = p.id and p.sellerId = :sellerId order by i.id desc")
    List<OrderItem> findBySellerId(@Param("sellerId") Long sellerId);
}
