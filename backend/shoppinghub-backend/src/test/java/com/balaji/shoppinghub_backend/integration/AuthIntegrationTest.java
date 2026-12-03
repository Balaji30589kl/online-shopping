package com.balaji.shoppinghub_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AuthIntegrationTest extends IntegrationTestBase {

    @Test
    void registerStoresBcryptHashAndNeverReturnsPassword() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", "bob", "email", "Bob@Test.local", "password", "Secret@123"))))
           .andExpect(status().isCreated())
           .andExpect(jsonPath("$.username").value("bob"))
           .andExpect(jsonPath("$.email").value("bob@test.local"))
           .andExpect(jsonPath("$.role").value("USER"))
           .andExpect(jsonPath("$.password").doesNotExist());

        String stored = userRepository.findByUsername("bob").orElseThrow().getPassword();
        assertThat(stored).startsWith("$2").isNotEqualTo("Secret@123");
    }

    @Test
    void cannotSelfRegisterAsAdmin() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", "eve", "email", "eve@test.local",
                        "password", "Secret@123", "role", "ADMIN"))))
           .andExpect(status().isForbidden());
        assertThat(userRepository.existsByUsername("eve")).isFalse();
    }

    @Test
    void duplicateUsernameOrEmailIsConflict() throws Exception {
        register("carol", "Secret@123", "USER");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", "carol", "email", "other@test.local", "password", "Secret@123"))))
           .andExpect(status().isConflict())
           .andExpect(jsonPath("$.message").value("Username already exists"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", "carol2", "email", "carol@test.local", "password", "Secret@123"))))
           .andExpect(status().isConflict());
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", "x", "email", "not-an-email", "password", "123"))))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.message").value("Validation failed"))
           .andExpect(jsonPath("$.fieldErrors.username").exists())
           .andExpect(jsonPath("$.fieldErrors.email").exists())
           .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginWorksWithUsernameOrEmailAndReturnsJwt() throws Exception {
        register("dave", "Secret@123", "SELLER");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("usernameOrEmail", "dave@test.local", "password", "Secret@123"))))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.token").isNotEmpty())
           .andExpect(jsonPath("$.role").value("SELLER"))
           .andExpect(jsonPath("$.userId").isNumber());
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameGeneric401() throws Exception {
        register("erin", "Secret@123", "USER");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("usernameOrEmail", "erin", "password", "wrong"))))
           .andExpect(status().isUnauthorized())
           .andExpect(jsonPath("$.message").value("Invalid username/email or password"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("usernameOrEmail", "nobody", "password", "wrong"))))
           .andExpect(status().isUnauthorized())
           .andExpect(jsonPath("$.message").value("Invalid username/email or password"));
    }

    @Test
    void protectedEndpointRequiresValidToken() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized())
           .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer not.a.jwt"))
           .andExpect(status().isUnauthorized());

        String token = registerAndLogin("frank", "USER");
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.username").value("frank"));
    }

    @Test
    void adminAccountIsSeededAtStartup() throws Exception {
        String token = login(ADMIN, ADMIN_PASSWORD);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
           .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}
