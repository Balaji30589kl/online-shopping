package com.balaji.shoppinghub_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.balaji.shoppinghub_backend.dto.AddToCartRequest;
import com.balaji.shoppinghub_backend.exception.ApiException;
import com.balaji.shoppinghub_backend.service.CartService;
import com.balaji.shoppinghub_backend.service.OrderService;

class CartAndOrderIntegrationTest extends IntegrationTestBase {

    @Autowired private CartService cartService;
    @Autowired private OrderService orderService;

    private void addToCart(String token, long productId, int qty) throws Exception {
        mvc.perform(auth(post("/api/cart/items"), token).content(body(Map.of("productId", productId, "quantity", qty))))
           .andExpect(status().isOk());
    }

    @Test
    void fullCheckoutFlowComputesTotalsDecrementsStockAndClearsCart() throws Exception {
        String seller = registerAndLogin("shop", "SELLER");
        String buyer = registerAndLogin("buyer", "USER");
        long phone = createProduct(seller, "Phone", "10000.50", 5);
        long cable = createProduct(seller, "Cable", "199.75", 10);

        addToCart(buyer, phone, 1);
        addToCart(buyer, phone, 1); // same product again -> quantity merges to 2
        addToCart(buyer, cable, 3);

        mvc.perform(auth(get("/api/cart"), buyer))
           .andExpect(jsonPath("$.itemCount").value(2))
           .andExpect(jsonPath("$.items[0].quantity").value(2))
           .andExpect(jsonPath("$.totalAmount").value(20600.25)); // 2*10000.50 + 3*199.75

        mvc.perform(auth(post("/api/orders"), buyer).content(body(Map.of("shippingAddress", "12 MG Road, Bengaluru"))))
           .andExpect(status().isCreated())
           .andExpect(jsonPath("$.status").value("PENDING"))
           .andExpect(jsonPath("$.totalAmount").value(20600.25))
           .andExpect(jsonPath("$.items.length()").value(2))
           .andExpect(jsonPath("$.cancellable").value(true));

        assertThat(productRepository.findById(phone).orElseThrow().getStock()).isEqualTo(3);
        assertThat(productRepository.findById(cable).orElseThrow().getStock()).isEqualTo(7);
        mvc.perform(auth(get("/api/cart"), buyer)).andExpect(jsonPath("$.itemCount").value(0));
        mvc.perform(auth(get("/api/orders/my"), buyer)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void orderHistoryKeepsNameAndPriceSnapshotAfterProductChanges() throws Exception {
        String seller = registerAndLogin("shop2", "SELLER");
        String buyer = registerAndLogin("buyer2", "USER");
        long id = createProduct(seller, "Old Name", "100", 5);
        addToCart(buyer, id, 1);
        mvc.perform(auth(post("/api/orders"), buyer).content(body(Map.of("shippingAddress", "Some address 1"))))
           .andExpect(status().isCreated());

        mvc.perform(auth(put("/api/products/" + id), seller)
                .content(body(Map.of("name", "New Name", "price", "999", "stock", 5, "category", "X"))))
           .andExpect(status().isOk());
        mvc.perform(auth(delete("/api/products/" + id), seller)).andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/orders/my"), buyer))
           .andExpect(jsonPath("$[0].items[0].name").value("Old Name"))
           .andExpect(jsonPath("$[0].items[0].price").value(100.0));
    }

    @Test
    void cannotAddMoreThanAvailableStock() throws Exception {
        String seller = registerAndLogin("shop3", "SELLER");
        String buyer = registerAndLogin("buyer3", "USER");
        long id = createProduct(seller, "Rare Item", "50", 2);

        mvc.perform(auth(post("/api/cart/items"), buyer).content(body(Map.of("productId", id, "quantity", 3))))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.message").value("Only 2 unit(s) of Rare Item available"));
    }

    @Test
    void checkoutFailsAtomicallyWhenStockRanOut() throws Exception {
        String seller = registerAndLogin("shop4", "SELLER");
        String buyer = registerAndLogin("buyer4", "USER");
        long plenty = createProduct(seller, "Plenty", "10", 100);
        long scarce = createProduct(seller, "Scarce", "10", 2);
        addToCart(buyer, plenty, 5);
        addToCart(buyer, scarce, 2);

        // Stock drops after the item was put in the cart (e.g. another customer bought it).
        var p = productRepository.findById(scarce).orElseThrow();
        p.setStock(1);
        productRepository.save(p);

        mvc.perform(auth(post("/api/orders"), buyer).content(body(Map.of("shippingAddress", "Some address 1"))))
           .andExpect(status().isConflict());

        // Nothing was written: no order, stock of the other product untouched, cart kept.
        assertThat(orderRepository.count()).isZero();
        assertThat(productRepository.findById(plenty).orElseThrow().getStock()).isEqualTo(100);
        mvc.perform(auth(get("/api/cart"), buyer)).andExpect(jsonPath("$.itemCount").value(2));
    }

    @Test
    void emptyCartCannotBeCheckedOut() throws Exception {
        String buyer = registerAndLogin("buyer5", "USER");
        mvc.perform(auth(post("/api/orders"), buyer).content(body(Map.of("shippingAddress", "Some address 1"))))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.message").value("Your cart is empty"));
    }

    @Test
    void usersCannotSeeOrTouchEachOthersCartsAndOrders() throws Exception {
        String seller = registerAndLogin("shop6", "SELLER");
        String alice = registerAndLogin("alice", "USER");
        String mallory = registerAndLogin("mallory", "USER");
        long id = createProduct(seller, "Bag", "700", 5);
        addToCart(alice, id, 1);
        long aliceCartItem = cartItemRepository.findAll().get(0).getId();

        mvc.perform(auth(delete("/api/cart/items/" + aliceCartItem), mallory)).andExpect(status().isNotFound());
        mvc.perform(auth(put("/api/cart/items/" + aliceCartItem), mallory).content(body(Map.of("quantity", 5))))
           .andExpect(status().isNotFound());

        String order = mvc.perform(auth(post("/api/orders"), alice).content(body(Map.of("shippingAddress", "Alice street 1"))))
           .andReturn().getResponse().getContentAsString();
        long orderId = read(order).get("id").asLong();

        mvc.perform(auth(get("/api/orders/" + orderId), mallory)).andExpect(status().isNotFound());
        mvc.perform(auth(put("/api/orders/" + orderId + "/cancel"), mallory)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/orders/" + orderId), alice)).andExpect(status().isOk());
    }

    @Test
    void sellersAndAdminsHaveNoCart() throws Exception {
        String seller = registerAndLogin("shop7", "SELLER");
        mvc.perform(auth(get("/api/cart"), seller)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/cart"), login(ADMIN, ADMIN_PASSWORD))).andExpect(status().isForbidden());
    }

    @Test
    void cancellingRestoresStockAndShippedOrdersCannotBeCancelled() throws Exception {
        String seller = registerAndLogin("shop8", "SELLER");
        String buyer = registerAndLogin("buyer8", "USER");
        String admin = login(ADMIN, ADMIN_PASSWORD);
        long id = createProduct(seller, "Chair", "1500", 4);

        addToCart(buyer, id, 3);
        long first = read(mvc.perform(auth(post("/api/orders"), buyer)
                .content(body(Map.of("shippingAddress", "Some address 1")))).andReturn().getResponse().getContentAsString())
                .get("id").asLong();
        assertThat(productRepository.findById(id).orElseThrow().getStock()).isEqualTo(1);

        mvc.perform(auth(put("/api/orders/" + first + "/cancel"), buyer))
           .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(productRepository.findById(id).orElseThrow().getStock()).isEqualTo(4);

        addToCart(buyer, id, 1);
        long second = read(mvc.perform(auth(post("/api/orders"), buyer)
                .content(body(Map.of("shippingAddress", "Some address 1")))).andReturn().getResponse().getContentAsString())
                .get("id").asLong();
        mvc.perform(auth(put("/api/orders/" + second + "/status"), admin).content(body(Map.of("status", "CONFIRMED"))))
           .andExpect(status().isOk());
        mvc.perform(auth(put("/api/orders/" + second + "/status"), admin).content(body(Map.of("status", "SHIPPED"))))
           .andExpect(status().isOk());
        mvc.perform(auth(put("/api/orders/" + second + "/cancel"), buyer)).andExpect(status().isBadRequest());
    }

    /**
     * Two customers try to buy the last unit at the same instant. Thanks to the pessimistic row
     * lock in checkout, exactly one succeeds and stock never goes negative.
     */
    @Test
    void concurrentCheckoutsNeverOversell() throws Exception {
        String seller = registerAndLogin("shop9", "SELLER");
        registerAndLogin("racer1", "USER");
        registerAndLogin("racer2", "USER");
        long id = createProduct(seller, "Last Unit", "999", 1);
        long u1 = userRepository.findByUsername("racer1").orElseThrow().getId();
        long u2 = userRepository.findByUsername("racer2").orElseThrow().getId();
        cartService.addItem(u1, new AddToCartRequest(id, 1));
        cartService.addItem(u2, new AddToCartRequest(id, 1));

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> results = new ArrayList<>();
        for (long user : new long[] {u1, u2}) {
            Callable<Boolean> task = () -> {
                start.await();
                try {
                    orderService.placeOrder(user, "Race street 1");
                    return true;
                } catch (ApiException e) {
                    return false;
                }
            };
            results.add(pool.submit(task));
        }
        start.countDown();
        int successes = 0;
        for (Future<Boolean> f : results) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertThat(successes).isEqualTo(1);
        assertThat(productRepository.findById(id).orElseThrow().getStock()).isZero();
        assertThat(orderRepository.count()).isEqualTo(1);
    }
}
