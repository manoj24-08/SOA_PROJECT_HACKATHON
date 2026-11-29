package com.quickcart.product.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickcart.product.config.JwtUtil;
import com.quickcart.product.dto.ProductCreateRequest;
import com.quickcart.product.dto.ProductUpdateRequest;
import com.quickcart.product.entity.Product;
import com.quickcart.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Product Service - Controller & Security Integration Tests")
class ProductControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;

    private String customerToken;
    private String adminToken;
    private Product savedProduct;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();

        savedProduct = productRepository.save(
                new Product(null, "Organic Hass Avocado", "Produce", new BigDecimal("2.49"))
        );

        customerToken = "Bearer " + jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");
        adminToken = "Bearer " + jwtUtil.generateToken(999L, "admin@quickcart.com", "ROLE_ADMIN");
    }

    @Test
    @DisplayName("GET /api/products with valid CUSTOMER JWT should return 200 OK")
    void testGetProductsWithCustomerToken() throws Exception {
        mockMvc.perform(get("/api/products")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Organic Hass Avocado")))
                .andExpect(jsonPath("$[0].category", is("Produce")))
                .andExpect(jsonPath("$[0].price", is(2.49)));
    }

    @Test
    @DisplayName("GET /api/products/{id} with valid CUSTOMER JWT should return 200 OK")
    void testGetProductByIdWithCustomerToken() throws Exception {
        mockMvc.perform(get("/api/products/" + savedProduct.getProductId())
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId", is(savedProduct.getProductId().intValue())))
                .andExpect(jsonPath("$.name", is("Organic Hass Avocado")));
    }

    @Test
    @DisplayName("POST /api/products with valid ADMIN JWT should return 201 Created")
    void testCreateProductWithAdminToken() throws Exception {
        ProductCreateRequest request = new ProductCreateRequest("Almond Milk 64oz", "Dairy & Plant Milk", new BigDecimal("3.99"));

        mockMvc.perform(post("/api/products")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId", notNullValue()))
                .andExpect(jsonPath("$.name", is("Almond Milk 64oz")))
                .andExpect(jsonPath("$.category", is("Dairy & Plant Milk")))
                .andExpect(jsonPath("$.price", is(3.99)));
    }

    @Test
    @DisplayName("POST /api/products with CUSTOMER JWT should return 403 Forbidden")
    void testCreateProductWithCustomerTokenForbidden() throws Exception {
        ProductCreateRequest request = new ProductCreateRequest("Sneaky Product", "Snacks", new BigDecimal("1.99"));

        mockMvc.perform(post("/api/products")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @DisplayName("PUT /api/products/{id} with valid ADMIN JWT should return 200 OK")
    void testUpdateProductWithAdminToken() throws Exception {
        ProductUpdateRequest request = new ProductUpdateRequest("Organic Jumbo Avocado", "Produce", new BigDecimal("2.99"));

        mockMvc.perform(put("/api/products/" + savedProduct.getProductId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId", is(savedProduct.getProductId().intValue())))
                .andExpect(jsonPath("$.name", is("Organic Jumbo Avocado")))
                .andExpect(jsonPath("$.price", is(2.99)));
    }

    @Test
    @DisplayName("PUT /api/products/{id} with CUSTOMER JWT should return 403 Forbidden")
    void testUpdateProductWithCustomerTokenForbidden() throws Exception {
        ProductUpdateRequest request = new ProductUpdateRequest("Hacked Avocado", "Produce", new BigDecimal("0.01"));

        mockMvc.perform(put("/api/products/" + savedProduct.getProductId())
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @DisplayName("DELETE /api/products/{id} with valid ADMIN JWT should return 200 OK")
    void testDeleteProductWithAdminToken() throws Exception {
        mockMvc.perform(delete("/api/products/" + savedProduct.getProductId())
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Product deleted successfully")));

        // Verify product no longer exists
        mockMvc.perform(get("/api/products/" + savedProduct.getProductId())
                        .header("Authorization", adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/products/{id} with CUSTOMER JWT should return 403 Forbidden")
    void testDeleteProductWithCustomerTokenForbidden() throws Exception {
        mockMvc.perform(delete("/api/products/" + savedProduct.getProductId())
                        .header("Authorization", customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @DisplayName("GET /api/products without Authorization header should return 401 Unauthorized")
    void testGetProductsWithoutTokenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/products")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("GET /api/products with invalid JWT should return 401 Unauthorized")
    void testGetProductsWithInvalidTokenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer invalid.fake.token")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("POST /api/products with invalid request data should return 400 Bad Request")
    void testCreateProductValidationFailure() throws Exception {
        ProductCreateRequest invalidRequest = new ProductCreateRequest("", "", new BigDecimal("-5.00"));

        mockMvc.perform(post("/api/products")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.validationErrors", notNullValue()));
    }

    @Test
    @DisplayName("Response should include diagnostic X-Instance-Id and X-Instance-Port headers for load balancer verification")
    void testDiagnosticInstanceHeadersPresent() throws Exception {
        mockMvc.perform(get("/api/products")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Instance-Id"))
                .andExpect(header().exists("X-Instance-Port"));
    }
}
