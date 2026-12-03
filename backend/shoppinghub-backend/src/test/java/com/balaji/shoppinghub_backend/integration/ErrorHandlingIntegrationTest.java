package com.balaji.shoppinghub_backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Client mistakes must get a 4xx with the standard ApiError body - never a 500. */
class ErrorHandlingIntegrationTest extends IntegrationTestBase {

    @Test
    void wrongHttpMethodIs405() throws Exception {
        mvc.perform(delete("/api/health"))
           .andExpect(status().isMethodNotAllowed())
           .andExpect(jsonPath("$.status").value(405))
           .andExpect(jsonPath("$.path").value("/api/health"));
    }

    @Test
    void unsupportedContentTypeIs415() throws Exception {
        String seller = registerAndLogin("err_seller", "SELLER");
        mvc.perform(post("/api/products").header("Authorization", "Bearer " + seller)
                .contentType(MediaType.TEXT_PLAIN).content("not json"))
           .andExpect(status().isUnsupportedMediaType())
           .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void unknownEndpointIs404AndMalformedJsonIs400() throws Exception {
        String user = registerAndLogin("err_user", "USER");
        mvc.perform(get("/api/does-not-exist").header("Authorization", "Bearer " + user))
           .andExpect(status().isNotFound());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{bad json"))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.message").value("Malformed request"));
    }
}
