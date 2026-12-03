package com.balaji.shoppinghub_backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.repository.CartItemRepository;
import com.balaji.shoppinghub_backend.repository.OrderItemRepository;
import com.balaji.shoppinghub_backend.repository.OrderRepository;
import com.balaji.shoppinghub_backend.repository.ProductRepository;
import com.balaji.shoppinghub_backend.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Boots the full application (all layers, real security filter chain) against an in-memory H2
 * database and drives it through HTTP with MockMvc. Each test starts from an empty database,
 * apart from the admin account the seeder creates.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class IntegrationTestBase {

    protected static final String ADMIN = "admin";
    protected static final String ADMIN_PASSWORD = "Admin@123";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UserRepository userRepository;
    @Autowired protected ProductRepository productRepository;
    @Autowired protected CartItemRepository cartItemRepository;
    @Autowired protected OrderRepository orderRepository;
    @Autowired protected OrderItemRepository orderItemRepository;

    @BeforeEach
    void cleanDatabase() {
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.findAll().stream()
                .filter(u -> u.getRole() != Role.ADMIN)
                .forEach(userRepository::delete);
    }

    protected String body(Object value) throws Exception {
        return json.writeValueAsString(value);
    }

    protected JsonNode read(String content) throws Exception {
        return json.readTree(content);
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, String token) {
        return req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    protected void register(String username, String password, String role) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", username, "email", username + "@test.local",
                        "password", password, "role", role))))
           .andExpect(status().isCreated());
    }

    protected String login(String username, String password) throws Exception {
        String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("usernameOrEmail", username, "password", password))))
           .andExpect(status().isOk())
           .andReturn().getResponse().getContentAsString();
        return read(response).get("token").asText();
    }

    protected String registerAndLogin(String username, String role) throws Exception {
        register(username, "Secret@123", role);
        return login(username, "Secret@123");
    }

    /** Creates a product as the given seller and returns its id. */
    protected long createProduct(String sellerToken, String name, String price, int stock) throws Exception {
        String response = mvc.perform(auth(post("/api/products"), sellerToken)
                .content(body(Map.of("name", name, "description", name + " description",
                        "price", price, "stock", stock, "category", "Electronics"))))
           .andExpect(status().isCreated())
           .andReturn().getResponse().getContentAsString();
        return read(response).get("id").asLong();
    }
}
