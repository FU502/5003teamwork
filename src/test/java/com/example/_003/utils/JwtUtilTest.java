package com.example._003.utils;

import com.example._003.configure.OrderActor;
import com.example._003.configure.OrderActor.Role;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtUtilTest {
    private final JwtUtil jwt = new JwtUtil(key('a', 32));

    @Test
    void distinguishesAccountRolesWithTheSameNumericId() {
        String userToken = jwt.generateToken(1, Role.USER);
        String riderToken = jwt.generateToken(1, Role.RIDER);
        String courierToken = jwt.generateToken(1, Role.COURIER);

        assertNotEquals(userToken, riderToken);
        assertNotEquals(riderToken, courierToken);
        assertEquals(new OrderActor(1, Role.USER), jwt.parseActor(userToken));
        assertEquals(new OrderActor(1, Role.RIDER), jwt.parseActor(riderToken));
        assertEquals(new OrderActor(1, Role.COURIER), jwt.parseActor(courierToken));
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        String token = new JwtUtil(key('b', 32)).generateToken(1, Role.USER);

        assertThrows(JwtException.class, () -> jwt.parseActor(token));
    }

    @Test
    void rejectsMalformedTokens() {
        assertThrows(JwtException.class, () -> jwt.parseActor("not-a-jwt"));
    }

    @Test
    void requiresAtLeast32BytesForTheSigningKey() {
        assertThrows(JwtException.class, () -> new JwtUtil(key('a', 31)));
    }

    private static String key(char character, int length) {
        byte[] bytes = new byte[length];
        java.util.Arrays.fill(bytes, (byte) character);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
