package com.example._003.utils;

import com.example._003.configure.OrderActor;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class JwtUtil {
    private final SecretKey key;

    public JwtUtil(@Value("${APP_JWT_SECRET:}") String secret) {
        key = secret.isBlank()
                ? Jwts.SIG.HS256.key().build()
                : Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    public String generateToken(long accountId, OrderActor.Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(Long.toString(accountId))
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(24, ChronoUnit.HOURS)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public OrderActor parseActor(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String role = claims.get("role", String.class);
        if (role == null || claims.getExpiration() == null) {
            throw new IllegalArgumentException("Token is missing role or expiration");
        }
        return new OrderActor(Long.parseLong(claims.getSubject()), OrderActor.Role.valueOf(role));
    }
}
