package com.balaji.shoppinghub_backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;

class AdminIntegrationTest extends IntegrationTestBase {

    @Test
    void adminEndpointsAreForbiddenToOtherRoles() throws Exception {
        String user = registerAndLogin("plain", "USER");
        String seller = registerAndLogin("merchant", "SELLER");
        mvc.perform(auth(get("/api/admin/stats"), user)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/users"), seller)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/orders"), user)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
    }

    @Test
    void statsUsersAndOrderManagement() throws Exception {
        String admin = login(ADMIN, ADMIN_PASSWORD);
        String seller = registerAndLogin("merchant2", "SELLER");
        String buyer = registerAndLogin("shopper", "USER");
        long id = createProduct(seller, "Desk", "4000", 3);
        mvc.perform(auth(post("/api/cart/items"), buyer).content(body(Map.of("productId", id, "quantity", 2))));
        long orderId = read(mvc.perform(auth(post("/api/orders"), buyer)
                .content(body(Map.of("shippingAddress", "Some address 1")))).andReturn().getResponse().getContentAsString())
                .get("id").asLong();

        mvc.perform(auth(get("/api/admin/stats"), admin))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.totalUsers").value(3))
           .andExpect(jsonPath("$.customers").value(1))
           .andExpect(jsonPath("$.sellers").value(1))
           .andExpect(jsonPath("$.activeProducts").value(1))
           .andExpect(jsonPath("$.totalOrders").value(1))
           .andExpect(jsonPath("$.totalRevenue").value(8000.0))
           .andExpect(jsonPath("$.ordersByStatus.PENDING").value(1));

        mvc.perform(auth(get("/api/admin/users"), admin))
           .andExpect(jsonPath("$.length()").value(3))
           .andExpect(jsonPath("$[0].password").doesNotExist());

        mvc.perform(auth(get("/api/orders"), admin))
           .andExpect(jsonPath("$[0].username").value("shopper"));

        // Illegal jump is rejected, legal path is accepted.
        mvc.perform(auth(put("/api/orders/" + orderId + "/status"), admin).content(body(Map.of("status", "DELIVERED"))))
           .andExpect(status().isBadRequest());
        mvc.perform(auth(put("/api/orders/" + orderId + "/status"), admin).content(body(Map.of("status", "CONFIRMED"))))
           .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(auth(put("/api/orders/" + orderId + "/status"), admin).content(body(Map.of("status", "BOGUS"))))
           .andExpect(status().isBadRequest());

        // Cancelling removes the order from revenue.
        mvc.perform(auth(put("/api/orders/" + orderId + "/status"), admin).content(body(Map.of("status", "CANCELLED"))))
           .andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/stats"), admin)).andExpect(jsonPath("$.totalRevenue").value(0));
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }
}
