package com.example._003.utils;

import com.example._003.configure.AccountPrincipal;
import com.example._003.configure.AccountPrincipal.Role;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtUtilTest {
    private final JwtUtil jwt = new JwtUtil("a".repeat(32));

    @Test
    void distinguishesAccountRolesWithTheSameNumericId() {
        AccountPrincipal user = new AccountPrincipal(1, Role.USER);
        AccountPrincipal rider = new AccountPrincipal(1, Role.RIDER);
        String userToken = jwt.generateToken(user);
        String riderToken = jwt.generateToken(rider);

        assertNotEquals(userToken, riderToken);
        assertEquals(user, jwt.parseToken(userToken));
        assertEquals(rider, jwt.parseToken(riderToken));
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        String token = new JwtUtil("b".repeat(32))
                .generateToken(new AccountPrincipal(1, Role.USER));

        assertThrows(JwtException.class, () -> jwt.parseToken(token));
    }

    @Test
    void rejectsMalformedTokens() {
        assertThrows(JwtException.class, () -> jwt.parseToken("not-a-jwt"));
    }

    @Test
    void requiresAtLeast32BytesForTheSigningKey() {
        assertThrows(IllegalArgumentException.class, () -> new JwtUtil("a".repeat(31)));
    }
}
