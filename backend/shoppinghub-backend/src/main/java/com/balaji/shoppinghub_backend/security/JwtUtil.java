package com.balaji.shoppinghub_backend.security;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

/**
 * Issues and verifies JSON Web Tokens.
 *
 * A JWT has three Base64URL parts: header.payload.signature. The payload ("claims") here holds
 * sub = username, uid = user id, role = USER/SELLER/ADMIN, iat and exp. The signature is an
 * HMAC-SHA256 of header+payload using a server-side secret, so a client can read the claims but
 * cannot change them (e.g. upgrade its role) without the signature check failing.
 */
@Component
public class JwtUtil {

    private final Key signingKey;
    private final long expirationMs;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.expiration-ms}") long expirationMs) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 bytes for HS256");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
    }

    public String generateToken(User user) {
        Date now = new Date();
        return Jwts.builder()
                .setSubject(user.getUsername())
                .claim("uid", user.getId())
                .claim("role", user.getRole().name())
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + expirationMs))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Verifies signature and expiry, then maps the claims to an {@link AuthUser}.
     *
     * @throws JwtException if the token is malformed, tampered with or expired
     */
    public AuthUser parseToken(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
        Number uid = claims.get("uid", Number.class);
        String role = claims.get("role", String.class);
        if (uid == null || role == null) {
            throw new JwtException("Token is missing required claims");
        }
        return new AuthUser(uid.longValue(), claims.getSubject(), Role.valueOf(role));
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}
