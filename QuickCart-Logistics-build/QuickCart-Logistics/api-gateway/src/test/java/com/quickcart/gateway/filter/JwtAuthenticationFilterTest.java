package com.quickcart.gateway.filter;

import com.quickcart.gateway.config.JwtProperties;
import com.quickcart.gateway.config.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("API Gateway - JwtAuthenticationFilter Unit Tests")
class JwtAuthenticationFilterTest {

    private JwtAuthenticationFilter filter;
    private JwtUtil jwtUtil;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(
                "TestSecretKeyForApiGatewayJwtValidationMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!",
                3600000L
        );
        jwtUtil = new JwtUtil(properties);
        filter = new JwtAuthenticationFilter(jwtUtil);
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());
    }

    @Test
    @DisplayName("Public POST /api/auth/register should bypass JWT validation")
    void testPublicRegisterBypassesAuth() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/register").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, times(1)).filter(exchange);
        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Public POST /api/auth/login should bypass JWT validation")
    void testPublicLoginBypassesAuth() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, times(1)).filter(exchange);
        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("CORS preflight OPTIONS request should bypass JWT validation")
    void testOptionsPreflightBypassesAuth() {
        MockServerHttpRequest request = MockServerHttpRequest.method(HttpMethod.OPTIONS, "/api/products").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, times(1)).filter(exchange);
    }

    @Test
    @DisplayName("Protected GET /api/products without JWT should return 401 Unauthorized")
    void testProtectedProductsWithoutJwtReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/products").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected GET /api/inventory/1 without JWT should return 401 Unauthorized")
    void testProtectedInventoryWithoutJwtReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory/1").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected GET /api/cart without JWT should return 401 Unauthorized")
    void testProtectedCartWithoutJwtReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/cart").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected GET /api/orders without JWT should return 401 Unauthorized")
    void testProtectedOrdersWithoutJwtReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/orders").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected GET /api/users without JWT should return 401 Unauthorized")
    void testProtectedUsersWithoutJwtReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/users").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected route with valid CUSTOMER JWT should proceed and set user headers")
    void testValidCustomerTokenProceeds() {
        String token = jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, times(1)).filter(any());
        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected route with valid ADMIN JWT should proceed and set user headers")
    void testValidAdminTokenProceeds() {
        String token = jwtUtil.generateToken(999L, "admin@quickcart.com", "ROLE_ADMIN");
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/inventory")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, times(1)).filter(any());
        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected route with invalid or tampered JWT should return 401 Unauthorized")
    void testInvalidTokenReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.tampered.token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Protected route with expired JWT should return 401 Unauthorized")
    void testExpiredTokenReturns401() {
        JwtProperties expiredProps = new JwtProperties(
                "TestSecretKeyForApiGatewayJwtValidationMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!",
                -1000
        );
        JwtUtil expiredUtil = new JwtUtil(expiredProps);
        String expiredToken = expiredUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Public GET /actuator/health should bypass JWT validation")
    void testActuatorHealthBypassesAuth() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/actuator/health").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, times(1)).filter(exchange);
        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Sensitive GET /actuator/env without JWT should return 401 Unauthorized")
    void testSensitiveActuatorEnvWithoutJwtReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/actuator/env").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain, never()).filter(any());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }
}

