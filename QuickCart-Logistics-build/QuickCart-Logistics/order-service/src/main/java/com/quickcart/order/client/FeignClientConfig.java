package com.quickcart.order.client;

import com.quickcart.order.config.JwtUtil;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Feign Client configuration for propagating JWT authentication headers to downstream services.
 *
 * ARCHITECTURAL CONTEXT - SERVICE-TO-SERVICE AUTHORIZATION:
 * Inventory Service restricts stock mutations (deductions via POST /api/inventory/{id}/deduct and
 * updates via PUT /api/inventory/{id}) to administrative callers (ROLE_ADMIN).
 *
 * When an authenticated CUSTOMER places an order, the Order Service coordinates inventory deduction
 * on behalf of the fulfillment platform. To avoid granting end customers administrative permissions
 * on Inventory APIs, Order Service leverages service-to-service authorization:
 * - Order Service signs a dedicated internal system token with role ROLE_ADMIN and subject "system:order-service".
 * - This token is used strictly on outbound service-to-service HTTP headers towards Inventory Service.
 * - This token does NOT represent the customer's identity and is NEVER exposed in any API response or logged.
 * - The signing secret is externalized via application.yml / environment variables.
 */
@Configuration
public class FeignClientConfig {

    private static final Logger log = LoggerFactory.getLogger(FeignClientConfig.class);

    private final JwtUtil jwtUtil;

    public FeignClientConfig(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Bean
    public RequestInterceptor requestInterceptor() {
        return (RequestTemplate template) -> {
            String url = template.url() != null ? template.url() : "";

            // For internal stock mutations and compensations, inject service-to-service admin credentials
            if (url.contains("/deduct") || (template.method().equalsIgnoreCase("PUT") && url.contains("/inventory"))) {
                String serviceToken = "Bearer " + jwtUtil.generateToken(0L, "system:order-service", "ROLE_ADMIN");
                template.header("Authorization", serviceToken);
                return;
            }

            // Propagate incoming user JWT token for catalog reads if present
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String authHeader = request.getHeader("Authorization");
                if (authHeader != null && !authHeader.isBlank()) {
                    template.header("Authorization", authHeader);
                    return;
                }
            }

            // Fallback for internal / asynchronous background service calls
            String serviceToken = "Bearer " + jwtUtil.generateToken(0L, "system:order-service", "ROLE_ADMIN");
            template.header("Authorization", serviceToken);
        };
    }
}

