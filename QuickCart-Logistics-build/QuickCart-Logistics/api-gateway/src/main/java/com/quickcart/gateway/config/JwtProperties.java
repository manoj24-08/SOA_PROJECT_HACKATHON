package com.quickcart.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties binding for QuickCart JWT settings in API Gateway.
 */
@Configuration
@ConfigurationProperties(prefix = "quickcart.jwt")
public class JwtProperties {

    private String secret = "QuickCartLogisticsSecretKeyForJwtSigningMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!";
    private long expirationMs = 86400000; // 24 hours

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
