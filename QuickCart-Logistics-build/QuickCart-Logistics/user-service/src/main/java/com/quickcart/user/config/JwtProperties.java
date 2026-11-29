package com.quickcart.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for JWT generation and verification.
 */
@Configuration
@ConfigurationProperties(prefix = "quickcart.jwt")
public class JwtProperties {

    /**
     * Secret key for HMAC-SHA256 token signing (min 256 bits).
     * Configured via environment variable QUICKCART_JWT_SECRET or application.yml.
     */
    private String secret = "QuickCartLogisticsSecretKeyForJwtSigningMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!";

    /**
     * Token expiration duration in milliseconds (default: 86400000 ms = 24 hours).
     */
    private long expirationMs = 86400000L;

    public JwtProperties() {
    }

    public JwtProperties(String secret, long expirationMs) {
        this.secret = secret;
        this.expirationMs = expirationMs;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public void setExpirationMs(long expirationMs) {
        this.expirationMs = expirationMs;
    }
}
