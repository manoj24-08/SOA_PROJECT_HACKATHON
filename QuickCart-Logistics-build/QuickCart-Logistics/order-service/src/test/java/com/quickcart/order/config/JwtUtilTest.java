package com.quickcart.order.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Order Service - JwtUtil Unit Tests")
class JwtUtilTest {

    private JwtUtil jwtUtil;
    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties(
                "QuickCartLogisticsSecretKeyForJwtSigningMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!",
                3600000 // 1 hour
        );
        jwtUtil = new JwtUtil(jwtProperties);
    }

    @Test
    @DisplayName("Should generate valid JWT token with claims and parse them successfully")
    void testGenerateAndParseToken() {
        String token = jwtUtil.generateToken(10L, "customer@quickcart.com", "ROLE_CUSTOMER");
        assertNotNull(token);

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("customer@quickcart.com", jwtUtil.extractEmail(token));
        assertEquals(10L, jwtUtil.extractUserId(token));
        assertEquals("ROLE_CUSTOMER", jwtUtil.extractRole(token));
    }

    @Test
    @DisplayName("Should reject invalid or tampered JWT token")
    void testRejectInvalidToken() {
        String invalidToken = "eyJhbGciOiJIUzI1NiJ9.invalidPayload.invalidSignature";
        assertFalse(jwtUtil.validateToken(invalidToken));
    }

    @Test
    @DisplayName("Should reject expired JWT token")
    void testRejectExpiredToken() {
        JwtProperties expiredProperties = new JwtProperties(
                "QuickCartLogisticsSecretKeyForJwtSigningMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!",
                -1000 // Expired 1 second ago
        );
        JwtUtil expiredJwtUtil = new JwtUtil(expiredProperties);
        String expiredToken = expiredJwtUtil.generateToken(5L, "expired@quickcart.com", "ROLE_CUSTOMER");

        assertFalse(jwtUtil.validateToken(expiredToken));
    }
}
