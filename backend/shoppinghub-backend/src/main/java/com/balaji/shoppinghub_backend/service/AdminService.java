package com.balaji.shoppinghub_backend.service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.balaji.shoppinghub_backend.dto.AdminStatsResponse;
import com.balaji.shoppinghub_backend.entity.OrderStatus;
import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.repository.OrderRepository;
import com.balaji.shoppinghub_backend.repository.ProductRepository;
import com.balaji.shoppinghub_backend.repository.UserRepository;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public AdminService(UserRepository userRepository, ProductRepository productRepository,
                        OrderRepository orderRepository) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    /** Aggregates are computed in the database (COUNT / SUM), not by loading every row into memory. */
    @Transactional(readOnly = true)
    public AdminStatsResponse stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Arrays.stream(OrderStatus.values())
                .forEach(s -> byStatus.put(s.name(), orderRepository.countByStatus(s)));
        return new AdminStatsResponse(
                userRepository.count(),
                userRepository.countByRole(Role.USER),
                userRepository.countByRole(Role.SELLER),
                productRepository.countByActiveTrue(),
                orderRepository.count(),
                orderRepository.totalRevenue(),
                byStatus);
    }
}
