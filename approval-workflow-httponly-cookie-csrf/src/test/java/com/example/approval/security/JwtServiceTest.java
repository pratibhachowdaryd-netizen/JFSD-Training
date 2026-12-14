package com.example.approval.security;

import com.example.approval.model.User;
import com.example.approval.model.enums.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String VALID_SECRET = Base64.getEncoder()
            .encodeToString("TestSecretKeyForUnitTestingAtLeast32BytesLong!".getBytes(StandardCharsets.UTF_8));

    @Test
    void generateAndValidateTokenSucceeds() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600000L);
        User user = new User();
        user.setId("6744b0a1f1a2b3c4d5e6f004");
        user.setEmail("asha@approvalflow.test");
        user.setRole(Role.USER);
        user.setActive(true);

        String token = jwtService.generateToken(new UserPrincipal(user));

        assertTrue(jwtService.isValid(token));
        assertEquals("6744b0a1f1a2b3c4d5e6f004", jwtService.extractUserId(token));
        assertEquals(3600000L, jwtService.getExpirationMs());
    }

    @Test
    void tamperedOrExpiredTokenIsRejected() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600000L);
        User user = new User();
        user.setId("6744b0a1f1a2b3c4d5e6f004");
        user.setEmail("asha@approvalflow.test");
        user.setRole(Role.USER);

        String validToken = jwtService.generateToken(new UserPrincipal(user));
        String tampered = validToken.substring(0, validToken.length() - 2) + "xx";
        assertFalse(jwtService.isValid(tampered));

        SecretKey otherKey = Keys.hmacShaKeyFor(
                "AnotherCompletelyDifferentKeyAtLeast32Bytes!".getBytes(StandardCharsets.UTF_8));
        String wrongSig = Jwts.builder().subject("123").signWith(otherKey).compact();
        assertFalse(jwtService.isValid(wrongSig));

        JwtService expiredService = new JwtService(VALID_SECRET, -1000L);
        String expired = expiredService.generateToken(new UserPrincipal(user));
        assertFalse(jwtService.isValid(expired));
    }

    @Test
    void shortSecretThrowsIllegalArgument() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(shortSecret, 3600000L));
    }
}
