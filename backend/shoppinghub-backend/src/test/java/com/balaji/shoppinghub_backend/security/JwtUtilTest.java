package com.balaji.shoppinghub_backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.entity.User;

import io.jsonwebtoken.JwtException;

class JwtUtilTest {

    private static final String SECRET = "unit-test-secret-key-long-enough-for-hs256!!";

    private static User user() {
        User u = new User("alice", "alice@test.local", "hash", Role.SELLER);
        u.setId(42L);
        return u;
    }

    @Test
    void tokenRoundTripPreservesIdentityAndRole() {
        JwtUtil jwt = new JwtUtil(SECRET, 60_000);
        AuthUser parsed = jwt.parseToken(jwt.generateToken(user()));
        assertThat(parsed).isEqualTo(new AuthUser(42L, "alice", Role.SELLER));
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtUtil jwt = new JwtUtil(SECRET, 60_000);
        String token = jwt.generateToken(user());
        // Flip one character in the signature part.
        char last = token.charAt(token.length() - 2);
        String tampered = token.substring(0, token.length() - 2) + (last == 'A' ? 'B' : 'A') + token.charAt(token.length() - 1);
        assertThatThrownBy(() -> jwt.parseToken(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String foreign = new JwtUtil("a-completely-different-secret-key-0123456789", 60_000).generateToken(user());
        assertThatThrownBy(() -> new JwtUtil(SECRET, 60_000).parseToken(foreign)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtUtil jwt = new JwtUtil(SECRET, -1_000);
        String token = jwt.generateToken(user());
        assertThatThrownBy(() -> jwt.parseToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtUtil("too-short", 60_000)).isInstanceOf(IllegalStateException.class);
    }
}
