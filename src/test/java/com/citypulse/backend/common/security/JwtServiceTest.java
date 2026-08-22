package com.citypulse.backend.common.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private static final String SECRET = "test-jwt-secret-key-for-unit-tests-must-be-at-least-64-characters-long-so-here-it-is";

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, 900000, 604800000);
    }

    @Test
    void shouldGenerateAndValidateAccessToken() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateAccessToken(userId, "CITIZEN", "Test User");

        assertTrue(jwtService.isValidToken(token));
        assertEquals(userId, jwtService.getUserId(token));
        assertEquals("CITIZEN", jwtService.getRole(token));
        assertEquals("Test User", jwtService.getName(token));
        assertFalse(jwtService.isRefreshToken(token));
    }

    @Test
    void shouldGenerateRefreshToken() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateRefreshToken(userId);

        assertTrue(jwtService.isValidToken(token));
        assertTrue(jwtService.isRefreshToken(token));
        assertEquals(userId, jwtService.getUserId(token));
    }

    @Test
    void shouldRejectInvalidToken() {
        assertFalse(jwtService.isValidToken("invalid.token.here"));
        assertFalse(jwtService.isValidToken(""));
        assertFalse(jwtService.isValidToken(null));
    }

    @Test
    void shouldRejectExpiredToken() {
        JwtService shortLived = new JwtService(SECRET, 1, 1); // 1ms expiry
        UUID userId = UUID.randomUUID();
        String token = shortLived.generateAccessToken(userId, "ADMIN", "Admin");

        try { Thread.sleep(50); } catch (InterruptedException ignored) {}

        assertFalse(shortLived.isValidToken(token));
    }
}
