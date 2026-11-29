package com.quickcart.gateway.filter;

import com.quickcart.gateway.config.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Global Gateway filter performing centralized, stateless JWT authentication.
 *
 * ARCHITECTURAL DEFENSE-IN-DEPTH:
 * 1. Public endpoints (POST /api/auth/register, POST /api/auth/login, OPTIONS preflight) bypass JWT validation.
 * 2. Protected endpoints (/api/products/**, /api/inventory/**, /api/cart/**, /api/orders/**, /api/users/**)
 *    require a valid, unexpired, signature-verified Bearer JWT.
 * 3. Rejects invalid/missing tokens at the perimeter with HTTP 401 Unauthorized.
 * 4. Preserves and forwards standard Authorization: Bearer <JWT> header downstream.
 * 5. Downstream microservices continue to enforce their own Spring Security filters and role-based authorization.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final List<String> PUBLIC_ENDPOINTS = List.of(
            "/api/auth/register",
            "/api/auth/login",
            "/actuator/health"
    );

    private final JwtUtil jwtUtil;

    public JwtAuthenticationFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }


    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        HttpMethod method = request.getMethod();

        // 1. Allow CORS preflight OPTIONS requests without JWT validation
        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange);
        }

        // 2. Allow public authentication endpoints and actuator health checks
        if (isPublicEndpoint(path, method)) {
            return chain.filter(exchange);
        }

        // 3. Check for Authorization header on protected routes
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("Unauthorized access attempt to {}: Missing or invalid Authorization header", path);
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED, "Missing or malformed Authorization header");
        }

        String token = authHeader.substring(7).trim();

        // 4. Validate JWT token signature and expiration statelessly
        if (!jwtUtil.validateToken(token)) {
            log.warn("Unauthorized access attempt to {}: Invalid, expired, or tampered JWT token", path);
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED, "Invalid, expired, or tampered JWT token");
        }

        // 5. Extract user claims and forward context downstream while preserving Authorization header
        try {
            Long userId = jwtUtil.extractUserId(token);
            String role = jwtUtil.extractRole(token);
            String email = jwtUtil.extractEmail(token);

            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-User-Id", userId != null ? String.valueOf(userId) : "")
                    .header("X-User-Role", role != null ? role : "")
                    .header("X-User-Email", email != null ? email : "")
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (Exception e) {
            log.error("Failed to extract claims from valid token: {}", e.getMessage());
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED, "Failed to process authentication claims");
        }
    }

    private boolean isPublicEndpoint(String path, HttpMethod method) {
        return PUBLIC_ENDPOINTS.stream().anyMatch(path::equalsIgnoreCase);
    }


    private Mono<Void> writeErrorResponse(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String path = exchange.getRequest().getPath().value();
        String jsonBody = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
                Instant.now().toString(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path
        );

        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // High priority filter before standard routing filters
        return -100;
    }
}
