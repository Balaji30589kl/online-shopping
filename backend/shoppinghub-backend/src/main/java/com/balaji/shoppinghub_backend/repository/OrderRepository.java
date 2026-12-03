package com.balaji.shoppinghub_backend.repository;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.balaji.shoppinghub_backend.entity.Order;
import com.balaji.shoppinghub_backend.entity.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUserIdOrderByOrderDateDesc(Long userId);

    List<Order> findAllByOrderByOrderDateDesc();

    long countByStatus(OrderStatus status);

    /** Revenue = sum of all orders that were not cancelled. */
    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.status <> com.balaji.shoppinghub_backend.entity.OrderStatus.CANCELLED")
    BigDecimal totalRevenue();
}
