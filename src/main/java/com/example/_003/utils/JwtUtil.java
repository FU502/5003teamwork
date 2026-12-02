package com.example._003.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
public class JwtUtil {

    // 密钥（必须至少 32 个字符，否则 HMAC-SHA256 会报错）
    private static final String SECRET_STRING = "YourSuperSecretKeyForJwtTokenMustBeLongEnough123456!";
    private final SecretKey key = Keys.hmacShaKeyFor(SECRET_STRING.getBytes());

    // 过期时间：24小时（毫秒）
    private static final long EXPIRATION_TIME = 86400000;

    /**
     * 生成 Token
     */
    public String generateToken(String phone) {
        return Jwts.builder()
                .subject(phone) // 主题，一般存用户唯一标识
                .issuedAt(new Date()) // 签发时间
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_TIME)) // 过期时间
                .signWith(key) // 签名
                .compact();
    }

    /**
     * 解析 Token 获取 Claims
     */
    public Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 验证 Token 是否有效
     */
    public boolean validateToken(String token) {
        try {
            extractClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 从 Token 中获取手机号（用户名）
     */
    public String getPhoneFromToken(String token) {
        return extractClaims(token).getSubject();
    }
}