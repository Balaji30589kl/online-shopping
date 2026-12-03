package com.balaji.shoppinghub_backend.entity;

/**
 * The three actors of the platform.
 * <ul>
 *   <li>USER   - a customer: browses products, manages a cart, places and cancels orders.</li>
 *   <li>SELLER - lists and manages their own products.</li>
 *   <li>ADMIN  - platform operator: sees everything, moderates products, drives order status.</li>
 * </ul>
 * ADMIN can never be chosen at registration; it is created by the start-up seeder.
 */
public enum Role {
    ADMIN,
    SELLER,
    USER
}
