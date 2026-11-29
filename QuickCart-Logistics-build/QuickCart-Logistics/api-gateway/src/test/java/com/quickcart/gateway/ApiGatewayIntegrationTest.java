package com.quickcart.gateway;

import com.quickcart.gateway.config.JwtProperties;
import com.quickcart.gateway.config.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.hamcrest.Matchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("API Gateway - WebTestClient Security & Routing Integration Tests")
class ApiGatewayIntegrationTest {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private JwtProperties jwtProperties;

    private String validCustomerToken;
    private String validAdminToken;

    @BeforeEach
    void setUp() {
        validCustomerToken = "Bearer " + jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");
        validAdminToken = "Bearer " + jwtUtil.generateToken(999L, "admin@quickcart.com", "ROLE_ADMIN");
    }

    @Test
    @DisplayName("Protected GET /api/products without JWT should return HTTP 401 Unauthorized")
    void testGetProductsUnauthenticated() {
        webTestClient.get()
                .uri("/api/products")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized")
                .jsonPath("$.message").isEqualTo("Missing or malformed Authorization header")
                .jsonPath("$.path").isEqualTo("/api/products")
                .jsonPath("$.timestamp").isNotEmpty();
    }

    @Test
    @DisplayName("Protected GET /api/inventory/1 without JWT should return HTTP 401 Unauthorized")
    void testGetInventoryUnauthenticated() {
        webTestClient.get()
                .uri("/api/inventory/1")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("Protected GET /api/cart without JWT should return HTTP 401 Unauthorized")
    void testGetCartUnauthenticated() {
        webTestClient.get()
                .uri("/api/cart")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("Protected GET /api/orders without JWT should return HTTP 401 Unauthorized")
    void testGetOrdersUnauthenticated() {
        webTestClient.get()
                .uri("/api/orders")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("Protected GET /api/users without JWT should return HTTP 401 Unauthorized")
    void testGetUsersUnauthenticated() {
        webTestClient.get()
                .uri("/api/users")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("Protected route with invalid JWT should return HTTP 401 Unauthorized")
    void testInvalidJwtRejected() {
        webTestClient.get()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer totally.invalid.tampered.token")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized")
                .jsonPath("$.message").isEqualTo("Invalid, expired, or tampered JWT token");
    }

    @Test
    @DisplayName("Protected route with expired JWT should return HTTP 401 Unauthorized")
    void testExpiredJwtRejected() {
        JwtProperties expiredProps = new JwtProperties(jwtProperties.getSecret(), -5000);
        JwtUtil expiredUtil = new JwtUtil(expiredProps);
        String expiredToken = expiredUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");

        webTestClient.get()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized")
                .jsonPath("$.message").isEqualTo("Invalid, expired, or tampered JWT token");
    }

    @Test
    @DisplayName("CORS preflight OPTIONS /api/products should return 200 OK with access control headers for allowed origin")
    void testCorsPreflightAllowedOrigin() {
        webTestClient.options()
                .uri("/api/products")
                .header("Origin", "http://localhost:3000")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "Authorization,Content-Type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().value("Access-Control-Allow-Origin", is("http://localhost:3000"))
                .expectHeader().value("Access-Control-Allow-Methods", containsString("GET"))
                .expectHeader().value("Access-Control-Allow-Headers", containsString("Authorization"))
                .expectHeader().value("Access-Control-Allow-Credentials", is("true"));
    }

    @Test
    @DisplayName("CORS preflight with unauthorized arbitrary origin should NOT return Access-Control-Allow-Origin")
    void testCorsPreflightUnauthorizedOrigin() {
        webTestClient.options()
                .uri("/api/products")
                .header("Origin", "http://malicious-attacker.com")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "Authorization,Content-Type")
                .exchange()
                .expectHeader().doesNotExist("Access-Control-Allow-Origin");
    }

    @Test
    @DisplayName("Public GET /actuator/health should be accessible without JWT")
    void testActuatorHealthAccessible() {
        webTestClient.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    @DisplayName("Sensitive actuator endpoints like /actuator/env must not be exposed (returns 404 Not Found)")
    void testSensitiveActuatorEnvNotExposed() {
        webTestClient.get()
                .uri("/actuator/env")
                .exchange()
                .expectStatus().isNotFound();
    }


    @Test
    @DisplayName("Error responses should never leak JWT signing secrets")
    void testErrorResponsePrivacy() {
        webTestClient.get()
                .uri("/api/products")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody(String.class)
                .value(not(containsString("QuickCartLogisticsSecretKey")));
    }

    @Autowired
    private org.springframework.cloud.gateway.route.RouteLocator routeLocator;

    @Test
    @DisplayName("Gateway routes must strictly use lb:// service discovery URIs without hardcoded host URLs")
    void testRoutesUseServiceDiscoveryScheme() {
        var routes = routeLocator.getRoutes().collectList().block();
        org.junit.jupiter.api.Assertions.assertNotNull(routes);
        org.junit.jupiter.api.Assertions.assertFalse(routes.isEmpty());

        for (var route : routes) {
            String uriStr = route.getUri().toString();
            // Verify all microservice routes use lb:// and none use hardcoded localhost/ip addresses
            if (route.getId().endsWith("-route")) {
                org.junit.jupiter.api.Assertions.assertTrue(
                        uriStr.startsWith("lb://"),
                        "Route " + route.getId() + " must use lb:// URI scheme but was: " + uriStr
                );
                org.junit.jupiter.api.Assertions.assertFalse(
                        uriStr.contains("localhost") || uriStr.contains("127.0.0.1"),
                        "Route " + route.getId() + " must not contain hardcoded host: " + uriStr
                );
            }
        }
    }

    @Test
    @DisplayName("PRODUCT-SERVICE route must map to lb://PRODUCT-SERVICE for LoadBalancer resolution")
    void testProductServiceRouteConfiguredForLoadBalancing() {
        var routes = routeLocator.getRoutes().collectList().block();
        org.junit.jupiter.api.Assertions.assertNotNull(routes);

        var productRoute = routes.stream()
                .filter(r -> "product-service-route".equals(r.getId()))
                .findFirst()
                .orElse(null);

        org.junit.jupiter.api.Assertions.assertNotNull(productRoute, "product-service-route must be present");
        org.junit.jupiter.api.Assertions.assertEquals("lb://PRODUCT-SERVICE", productRoute.getUri().toString());
    }
}

