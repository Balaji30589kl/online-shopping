package com.balaji.shoppinghub_backend.config;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.balaji.shoppinghub_backend.entity.Product;
import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.entity.User;
import com.balaji.shoppinghub_backend.repository.ProductRepository;
import com.balaji.shoppinghub_backend.repository.UserRepository;

/**
 * Runs once at start-up.
 * <ul>
 *   <li>Always ensures an ADMIN account exists (admins cannot self-register).</li>
 *   <li>If {@code app.seed.demo-data=true} and there are no products yet, creates a demo seller,
 *       a demo customer and a small catalogue so the app is usable immediately.</li>
 * </ul>
 * Idempotent: running it again on a populated database changes nothing.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username}") private String adminUsername;
    @Value("${app.admin.email}") private String adminEmail;
    @Value("${app.admin.password}") private String adminPassword;
    @Value("${app.seed.demo-data}") private boolean seedDemoData;

    public DataSeeder(UserRepository userRepository, ProductRepository productRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        ensureUser(adminUsername, adminEmail, adminPassword, Role.ADMIN);

        if (seedDemoData && productRepository.count() == 0) {
            User seller = ensureUser("demo_seller", "seller@shoppinghub.local", "Seller@123", Role.SELLER);
            ensureUser("demo_user", "user@shoppinghub.local", "User@123", Role.USER);
            productRepository.saveAll(demoProducts(seller.getId()));
            log.info("Demo data created: demo_seller / Seller@123, demo_user / User@123");
        }
    }

    private User ensureUser(String username, String email, String rawPassword, Role role) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            log.info("Creating {} account '{}'", role, username);
            return userRepository.save(new User(username, email, passwordEncoder.encode(rawPassword), role));
        });
    }

    private static List<Product> demoProducts(Long sellerId) {
        return List.of(
            product("Wireless Headphones", "Over-ear Bluetooth headphones with active noise cancellation and 30-hour battery life.", "2499.00", 25, "Electronics", "1e3a8a", sellerId),
            product("Smart Watch", "Fitness tracking, heart-rate monitor and notifications on your wrist. Water resistant.", "3999.00", 15, "Electronics", "0f766e", sellerId),
            product("Mechanical Keyboard", "Compact 75% layout with hot-swappable switches and RGB backlight.", "3299.00", 10, "Electronics", "334155", sellerId),
            product("Cotton T-Shirt", "Breathable 100% organic cotton crew-neck tee. Regular fit.", "499.00", 60, "Fashion", "b91c1c", sellerId),
            product("Running Shoes", "Lightweight cushioned running shoes with breathable mesh upper.", "2199.00", 20, "Fashion", "c2410c", sellerId),
            product("Clean Code", "A Handbook of Agile Software Craftsmanship by Robert C. Martin.", "599.00", 30, "Books", "7c3aed", sellerId),
            product("Designing Data-Intensive Applications", "The big ideas behind reliable, scalable and maintainable systems by Martin Kleppmann.", "899.00", 12, "Books", "6d28d9", sellerId),
            product("Ceramic Coffee Mug", "350 ml matte-finish mug, microwave and dishwasher safe.", "299.00", 3, "Home", "a16207", sellerId));
    }

    private static Product product(String name, String description, String price, int stock,
                                   String category, String colour, Long sellerId) {
        return new Product(name, description, new BigDecimal(price), stock, category, svgImage(name, colour), sellerId);
    }

    /**
     * A small self-contained SVG banner as a data: URI, so the demo catalogue shows images
     * without depending on any external image host (works offline). Real products use a URL.
     */
    private static String svgImage(String label, String colour) {
        String text = label.length() > 24 ? label.substring(0, 22) + "..." : label;
        String svg = "<svg xmlns='http://www.w3.org/2000/svg' width='600' height='400' viewBox='0 0 600 400'>"
                + "<rect width='600' height='400' fill='#" + colour + "'/>"
                + "<text x='300' y='215' font-family='Arial,sans-serif' font-size='40' font-weight='bold' "
                + "fill='#ffffff' text-anchor='middle'>" + text + "</text></svg>";
        return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
    }
}
