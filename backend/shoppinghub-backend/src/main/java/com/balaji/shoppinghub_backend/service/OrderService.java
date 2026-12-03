package com.balaji.shoppinghub_backend.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.balaji.shoppinghub_backend.dto.OrderItemResponse;
import com.balaji.shoppinghub_backend.dto.OrderResponse;
import com.balaji.shoppinghub_backend.dto.SellerSaleResponse;
import com.balaji.shoppinghub_backend.entity.CartItem;
import com.balaji.shoppinghub_backend.entity.Order;
import com.balaji.shoppinghub_backend.entity.OrderItem;
import com.balaji.shoppinghub_backend.entity.OrderStatus;
import com.balaji.shoppinghub_backend.entity.Product;
import com.balaji.shoppinghub_backend.entity.User;
import com.balaji.shoppinghub_backend.exception.ApiException;
import com.balaji.shoppinghub_backend.repository.CartItemRepository;
import com.balaji.shoppinghub_backend.repository.OrderItemRepository;
import com.balaji.shoppinghub_backend.repository.OrderRepository;
import com.balaji.shoppinghub_backend.repository.ProductRepository;
import com.balaji.shoppinghub_backend.repository.UserRepository;
import com.balaji.shoppinghub_backend.security.AuthUser;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        CartItemRepository cartItemRepository, ProductRepository productRepository,
                        UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    /**
     * Checkout: converts the cart into an order in ONE database transaction (all-or-nothing).
     * <ol>
     *   <li>Lock every product row in the cart (SELECT ... FOR UPDATE), in ascending id order so
     *       two concurrent checkouts always lock in the same order and cannot deadlock.</li>
     *   <li>Validate availability and stock for every line <i>before</i> writing anything.</li>
     *   <li>Compute the total on the server, save the order and its items (with price snapshots),
     *       decrement stock, and empty the cart.</li>
     * </ol>
     * Any exception rolls the whole transaction back, so stock and orders never get out of sync.
     */
    @Transactional
    public OrderResponse placeOrder(Long userId, String shippingAddress) {
        List<CartItem> cart = new ArrayList<>(cartItemRepository.findByUserIdOrderByIdAsc(userId));
        if (cart.isEmpty()) {
            throw ApiException.badRequest("Your cart is empty");
        }
        cart.sort(Comparator.comparing(CartItem::getProductId));

        BigDecimal total = BigDecimal.ZERO;
        List<Product> lockedProducts = new ArrayList<>();
        for (CartItem line : cart) {
            Product product = productRepository.findByIdForUpdate(line.getProductId())
                    .filter(Product::isActive)
                    .orElseThrow(() -> ApiException.badRequest(
                            "A product in your cart is no longer available. Please review your cart."));
            if (product.getStock() < line.getQuantity()) {
                throw ApiException.conflict("Insufficient stock for " + product.getName()
                        + " (available: " + product.getStock() + ")");
            }
            lockedProducts.add(product);
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
        }

        Order order = orderRepository.save(new Order(userId, total, shippingAddress.trim()));

        List<OrderItem> items = new ArrayList<>();
        for (int i = 0; i < cart.size(); i++) {
            CartItem line = cart.get(i);
            Product product = lockedProducts.get(i);
            product.setStock(product.getStock() - line.getQuantity());
            items.add(new OrderItem(order.getId(), product.getId(), product.getName(),
                    line.getQuantity(), product.getPrice()));
        }
        orderItemRepository.saveAll(items);
        cartItemRepository.deleteAllByUserId(userId);

        return toResponses(List.of(order)).get(0);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listForUser(Long userId) {
        return toResponses(orderRepository.findByUserIdOrderByOrderDateDesc(userId));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listAll() {
        return toResponses(orderRepository.findAllByOrderByOrderDateDesc());
    }

    /** Sales report for a seller: which of their products were ordered, when, and in what state. */
    @Transactional(readOnly = true)
    public List<SellerSaleResponse> salesForSeller(Long sellerId) {
        List<OrderItem> lines = orderItemRepository.findBySellerId(sellerId);
        Map<Long, Order> orders = orderRepository
                .findAllById(lines.stream().map(OrderItem::getOrderId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Order::getId, Function.identity()));
        return lines.stream().map(i -> {
            Order o = orders.get(i.getOrderId());
            return new SellerSaleResponse(i.getOrderId(), o.getOrderDate(), o.getStatus().name(),
                    i.getProductId(), i.getProductName(), i.getQuantity(), i.getPrice(),
                    i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())));
        }).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long orderId, AuthUser me) {
        return toResponses(List.of(loadVisible(orderId, me))).get(0);
    }

    /** Customer-initiated cancellation of their own order. */
    @Transactional
    public OrderResponse cancel(Long orderId, AuthUser me) {
        Order order = loadVisible(orderId, me);
        if (!order.getStatus().isCancellable()) {
            throw ApiException.badRequest("Order cannot be cancelled once it is " + order.getStatus());
        }
        changeStatus(order, OrderStatus.CANCELLED);
        return toResponses(List.of(order)).get(0);
    }

    /** Admin moves an order along its lifecycle; illegal jumps are rejected. */
    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus next) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        if (!order.getStatus().canTransitionTo(next)) {
            throw ApiException.badRequest("Cannot change order status from " + order.getStatus() + " to " + next);
        }
        changeStatus(order, next);
        return toResponses(List.of(order)).get(0);
    }

    private void changeStatus(Order order, OrderStatus next) {
        if (next == OrderStatus.CANCELLED) {
            restock(order);
        }
        order.setStatus(next);
    }

    /** Puts the units of a cancelled order back into inventory. */
    private void restock(Order order) {
        List<OrderItem> items = new ArrayList<>(orderItemRepository.findByOrderId(order.getId()));
        items.sort(Comparator.comparing(OrderItem::getProductId));
        for (OrderItem item : items) {
            productRepository.findByIdForUpdate(item.getProductId())
                    .ifPresent(p -> p.setStock(p.getStock() + item.getQuantity()));
        }
    }

    /**
     * Customers can only see their own orders; admins can see all.
     * A foreign order answers 404 (not 403) so its existence is not revealed.
     */
    private Order loadVisible(Long orderId, AuthUser me) {
        return orderRepository.findById(orderId)
                .filter(o -> me.isAdmin() || o.getUserId().equals(me.id()))
                .orElseThrow(() -> ApiException.notFound("Order not found"));
    }

    /**
     * Builds response DTOs for many orders with a fixed number of queries (items, products, users)
     * regardless of how many orders there are - the fix for the classic N+1 query problem.
     */
    private List<OrderResponse> toResponses(List<Order> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Set<Long> orderIds = orders.stream().map(Order::getId).collect(Collectors.toSet());
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findByOrderIdIn(orderIds).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));

        Set<Long> productIds = itemsByOrder.values().stream().flatMap(Collection::stream)
                .map(OrderItem::getProductId).collect(Collectors.toSet());
        Map<Long, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        Set<Long> userIds = orders.stream().map(Order::getUserId).collect(Collectors.toSet());
        Map<Long, String> usernames = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername));

        return orders.stream().map(o -> {
            List<OrderItemResponse> lines = itemsByOrder.getOrDefault(o.getId(), List.of()).stream()
                    .map(i -> {
                        Product p = products.get(i.getProductId());
                        String name = i.getProductName() != null ? i.getProductName()
                                : p != null ? p.getName() : "Product #" + i.getProductId();
                        return new OrderItemResponse(i.getId(), i.getProductId(), name,
                                p != null ? p.getImageUrl() : null, i.getQuantity(), i.getPrice(),
                                i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())));
                    })
                    .toList();
            return new OrderResponse(o.getId(), o.getUserId(), usernames.get(o.getUserId()),
                    o.getTotalAmount(), o.getStatus().name(), o.getStatus().isCancellable(),
                    o.getOrderDate(), o.getShippingAddress(), lines);
        }).toList();
    }
}
