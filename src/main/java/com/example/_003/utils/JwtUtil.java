package com.example._003.utils;

import com.example._003.configure.AccountPrincipal;
import com.example._003.configure.AccountPrincipal.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtUtil {
    private static final String ISSUER = "5003teamwork";
    private static final Duration LIFETIME = Duration.ofHours(24);
    private final SecretKey key;

    public JwtUtil(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be at least 32 bytes");
        }
        key = Keys.hmacShaKeyFor(bytes);
    }

    public String generateToken(AccountPrincipal account) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(account.role().name() + ":" + account.id())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(LIFETIME)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public AccountPrincipal parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String subject = claims.getSubject();
        if (subject == null || claims.getExpiration() == null) {
            throw new IllegalArgumentException("Missing token claims");
        }
        String[] parts = subject.split(":", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid token subject");
        }
        return new AccountPrincipal(Long.parseLong(parts[1]), Role.valueOf(parts[0]));
    }
}
