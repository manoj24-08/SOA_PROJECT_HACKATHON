package com.quickcart.user.config;

import com.quickcart.user.entity.Role;
import com.quickcart.user.entity.User;
import com.quickcart.user.exception.InvalidJwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private JwtUtil jwtUtil;
    private JwtProperties jwtProperties;
    private User testUser;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret("UnitTestingJwtSecretKeyMustBeVerySecureAndLongEnoughForHS256Algorithm!");
        jwtProperties.setExpirationMs(3600000L); // 1 hour

        jwtUtil = new JwtUtil(jwtProperties);

        testUser = User.builder()
                .id(101L)
                .name("Jane Doe")
                .email("jane.doe@quickcart.com")
                .password("$2a$10$hashedpasswordplaceholder")
                .role(Role.CUSTOMER)
                .build();
    }

    @Test
    @DisplayName("Should successfully generate a valid signed JWT")
    void testGenerateToken() {
        String token = jwtUtil.generateToken(testUser);

        assertNotNull(token);
        assertTrue(token.split("\\.").length == 3);
        assertTrue(jwtUtil.validateToken(token));
        assertEquals("jane.doe@quickcart.com", jwtUtil.extractEmail(token));
        assertEquals(101L, jwtUtil.extractUserId(token));
        assertEquals("CUSTOMER", jwtUtil.extractRole(token));
    }

    @Test
    @DisplayName("Should extract correct claims from a valid token")
    void testExtractClaims() {
        String token = jwtUtil.generateToken(testUser);

        assertEquals("jane.doe@quickcart.com", jwtUtil.extractEmail(token));
        assertEquals(101L, jwtUtil.extractUserId(token));
        assertEquals("CUSTOMER", jwtUtil.extractRole(token));
    }

    @Test
    @DisplayName("Should reject an invalid or tampered JWT")
    void testInvalidToken() {
        String invalidToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.invalidpayload.invalidsignature";

        assertFalse(jwtUtil.validateToken(invalidToken));
        assertThrows(InvalidJwtException.class, () -> jwtUtil.extractClaims(invalidToken));
    }

    @Test
    @DisplayName("Should reject an expired JWT")
    void testExpiredToken() {
        // Create jwtUtil with negative expiration
        JwtProperties expiredProperties = new JwtProperties();
        expiredProperties.setSecret("UnitTestingJwtSecretKeyMustBeVerySecureAndLongEnoughForHS256Algorithm!");
        expiredProperties.setExpirationMs(-10000L); // expired 10s ago

        JwtUtil expiredJwtUtil = new JwtUtil(expiredProperties);
        String expiredToken = expiredJwtUtil.generateToken(testUser);

        assertFalse(jwtUtil.validateToken(expiredToken));
        assertThrows(InvalidJwtException.class, () -> jwtUtil.extractClaims(expiredToken));
    }
}
