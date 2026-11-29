package com.quickcart.gateway.config;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("API Gateway - JwtUtil Unit Tests")
class JwtUtilTest {

    private JwtUtil jwtUtil;
    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret("TestSecretKeyForApiGatewayJwtValidationMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!");
        jwtProperties.setExpirationMs(3600000); // 1 hour
        jwtUtil = new JwtUtil(jwtProperties);
    }

    @Test
    @DisplayName("Should generate and validate a valid JWT token")
    void testGenerateAndValidateToken() {
        String token = jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");

        assertNotNull(token);
        assertTrue(jwtUtil.validateToken(token));
        assertEquals("customer@quickcart.com", jwtUtil.extractEmail(token));
        assertEquals("ROLE_CUSTOMER", jwtUtil.extractRole(token));
        assertEquals(101L, jwtUtil.extractUserId(token));
    }

    @Test
    @DisplayName("Should reject tampered or corrupted JWT token")
    void testValidateTamperedToken() {
        String token = jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");
        String tampered = token.substring(0, token.length() - 5) + "abcde";

        assertFalse(jwtUtil.validateToken(tampered));
    }

    @Test
    @DisplayName("Should reject expired JWT token")
    void testValidateExpiredToken() {
        JwtProperties expiredProps = new JwtProperties(
                jwtProperties.getSecret(),
                -1000 // Expired in the past
        );
        JwtUtil expiredJwtUtil = new JwtUtil(expiredProps);
        String expiredToken = expiredJwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");

        assertFalse(jwtUtil.validateToken(expiredToken));
    }

    @Test
    @DisplayName("Should extract claims correctly")
    void testExtractClaims() {
        String token = jwtUtil.generateToken(202L, "admin@quickcart.com", "ROLE_ADMIN");
        Claims claims = jwtUtil.extractClaims(token);

        assertEquals("admin@quickcart.com", claims.getSubject());
        assertEquals("ROLE_ADMIN", claims.get("role", String.class));
        assertEquals(202, ((Number) claims.get("userId")).longValue());
    }
}
