package com.balaji.shoppinghub_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;

class ProductIntegrationTest extends IntegrationTestBase {

    private Map<String, Object> productBody(String name) {
        return Map.of("name", name, "price", "199.99", "stock", 5, "category", "Books");
    }

    @Test
    void catalogueIsPublicButCreatingRequiresSellerRole() throws Exception {
        String seller = registerAndLogin("seller1", "SELLER");
        String customer = registerAndLogin("cust1", "USER");
        createProduct(seller, "Laptop", "50000.00", 3);

        mvc.perform(get("/api/products")).andExpect(status().isOk())
           .andExpect(jsonPath("$.length()").value(1))
           .andExpect(jsonPath("$[0].name").value("Laptop"));

        mvc.perform(post("/api/products").contentType("application/json").content(body(productBody("Anon"))))
           .andExpect(status().isUnauthorized());
        mvc.perform(auth(post("/api/products"), customer).content(body(productBody("Nope"))))
           .andExpect(status().isForbidden());
    }

    @Test
    void sellerIdComesFromTokenNotFromRequestBody() throws Exception {
        String seller = registerAndLogin("seller2", "SELLER");
        Long sellerId = userRepository.findByUsername("seller2").orElseThrow().getId();

        String res = mvc.perform(auth(post("/api/products"), seller)
                .content(body(Map.of("name", "Pen", "price", "10", "stock", 1, "category", "Office", "sellerId", 99999))))
           .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(read(res).get("sellerId").asLong()).isEqualTo(sellerId);
    }

    @Test
    void invalidProductIsRejected() throws Exception {
        String seller = registerAndLogin("seller3", "SELLER");
        mvc.perform(auth(post("/api/products"), seller)
                .content(body(Map.of("name", "", "price", "-5", "stock", -1, "category", "X"))))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.fieldErrors.name").exists())
           .andExpect(jsonPath("$.fieldErrors.price").exists())
           .andExpect(jsonPath("$.fieldErrors.stock").exists());
    }

    @Test
    void sellerCannotModifyAnotherSellersProductButAdminCan() throws Exception {
        String owner = registerAndLogin("owner", "SELLER");
        String rival = registerAndLogin("rival", "SELLER");
        long id = createProduct(owner, "Camera", "15000", 4);

        mvc.perform(auth(put("/api/products/" + id), rival).content(body(productBody("Hacked"))))
           .andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/products/" + id), rival)).andExpect(status().isForbidden());

        String admin = login(ADMIN, ADMIN_PASSWORD);
        mvc.perform(auth(put("/api/products/" + id), admin).content(body(productBody("Moderated"))))
           .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Moderated"));
    }

    @Test
    void mineListsOnlyTheCallersProducts() throws Exception {
        String a = registerAndLogin("sellerA", "SELLER");
        String b = registerAndLogin("sellerB", "SELLER");
        createProduct(a, "A1", "1", 1);
        createProduct(a, "A2", "1", 1);
        createProduct(b, "B1", "1", 1);

        mvc.perform(auth(get("/api/products/mine"), a))
           .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void deleteIsSoftAndRemovesProductFromCarts() throws Exception {
        String seller = registerAndLogin("seller4", "SELLER");
        String customer = registerAndLogin("cust4", "USER");
        long id = createProduct(seller, "Lamp", "800", 5);
        mvc.perform(auth(post("/api/cart/items"), customer).content(body(Map.of("productId", id, "quantity", 1))))
           .andExpect(status().isOk());

        mvc.perform(auth(delete("/api/products/" + id), seller)).andExpect(status().isNoContent());

        assertThat(productRepository.findById(id)).get().extracting("active").isEqualTo(false);
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/products")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(get("/api/cart"), customer)).andExpect(jsonPath("$.itemCount").value(0));
    }

    @Test
    void searchAndCategoryFilters() throws Exception {
        String seller = registerAndLogin("seller5", "SELLER");
        createProduct(seller, "Gaming Mouse", "999", 5);
        mvc.perform(auth(post("/api/products"), seller).content(body(productBody("Novel"))))
           .andExpect(status().isCreated());

        mvc.perform(get("/api/products").param("search", "mouse")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/products").param("category", "books"))
           .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].name").value("Novel"));
    }

    @Test
    void sellerSalesShowOnlyTheirOwnProductsSold() throws Exception {
        String mine = registerAndLogin("seller6", "SELLER");
        String other = registerAndLogin("seller7", "SELLER");
        String buyer = registerAndLogin("cust6", "USER");
        long a = createProduct(mine, "Mine", "100", 5);
        long b = createProduct(other, "Theirs", "200", 5);
        mvc.perform(auth(post("/api/cart/items"), buyer).content(body(Map.of("productId", a, "quantity", 2))));
        mvc.perform(auth(post("/api/cart/items"), buyer).content(body(Map.of("productId", b, "quantity", 1))));
        mvc.perform(auth(post("/api/orders"), buyer).content(body(Map.of("shippingAddress", "Some address 1"))))
           .andExpect(status().isCreated());

        mvc.perform(auth(get("/api/orders/sales"), mine))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.length()").value(1))
           .andExpect(jsonPath("$[0].productName").value("Mine"))
           .andExpect(jsonPath("$[0].subtotal").value(200.0))
           .andExpect(jsonPath("$[0].status").value("PENDING"));
        mvc.perform(auth(get("/api/orders/sales"), buyer)).andExpect(status().isForbidden());
    }
}
