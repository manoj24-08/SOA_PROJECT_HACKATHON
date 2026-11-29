package com.quickcart.inventory.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickcart.inventory.config.JwtUtil;
import com.quickcart.inventory.dto.InventoryCreateRequest;
import com.quickcart.inventory.dto.InventoryDeductRequest;
import com.quickcart.inventory.dto.InventoryUpdateRequest;
import com.quickcart.inventory.entity.Inventory;
import com.quickcart.inventory.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Inventory Service - Controller & Security Integration Tests")
class InventoryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;

    private String customerToken;
    private String adminToken;
    private Inventory savedInventory;

    @BeforeEach
    void setUp() {
        inventoryRepository.deleteAll();

        savedInventory = inventoryRepository.save(
                new Inventory(10L, 50, LocalDateTime.now())
        );

        customerToken = "Bearer " + jwtUtil.generateToken(101L, "customer@quickcart.com", "ROLE_CUSTOMER");
        adminToken = "Bearer " + jwtUtil.generateToken(999L, "admin@quickcart.com", "ROLE_ADMIN");
    }

    @Test
    @DisplayName("GET /api/inventory with valid CUSTOMER JWT should return 200 OK")
    void testGetInventoryWithCustomerToken() throws Exception {
        mockMvc.perform(get("/api/inventory")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].productId", is(10)))
                .andExpect(jsonPath("$[0].availableQuantity", is(50)));
    }

    @Test
    @DisplayName("GET /api/inventory/{productId} with valid CUSTOMER JWT should return 200 OK")
    void testGetInventoryByProductIdWithCustomerToken() throws Exception {
        mockMvc.perform(get("/api/inventory/10")
                        .header("Authorization", customerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId", is(10)))
                .andExpect(jsonPath("$.availableQuantity", is(50)));
    }

    @Test
    @DisplayName("GET /api/inventory with valid ADMIN JWT should return 200 OK")
    void testGetInventoryWithAdminToken() throws Exception {
        mockMvc.perform(get("/api/inventory")
                        .header("Authorization", adminToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("POST /api/inventory with valid ADMIN JWT should return 201 Created")
    void testCreateInventoryWithAdminToken() throws Exception {
        InventoryCreateRequest request = new InventoryCreateRequest(20L, 100);

        mockMvc.perform(post("/api/inventory")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId", is(20)))
                .andExpect(jsonPath("$.availableQuantity", is(100)));
    }

    @Test
    @DisplayName("POST /api/inventory with CUSTOMER JWT should return 403 Forbidden")
    void testCreateInventoryWithCustomerTokenForbidden() throws Exception {
        InventoryCreateRequest request = new InventoryCreateRequest(30L, 20);

        mockMvc.perform(post("/api/inventory")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @DisplayName("PUT /api/inventory/{productId} with valid ADMIN JWT should return 200 OK")
    void testUpdateInventoryWithAdminToken() throws Exception {
        InventoryUpdateRequest request = new InventoryUpdateRequest(120);

        mockMvc.perform(put("/api/inventory/10")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId", is(10)))
                .andExpect(jsonPath("$.availableQuantity", is(120)));
    }

    @Test
    @DisplayName("PUT /api/inventory/{productId} with CUSTOMER JWT should return 403 Forbidden")
    void testUpdateInventoryWithCustomerTokenForbidden() throws Exception {
        InventoryUpdateRequest request = new InventoryUpdateRequest(999);

        mockMvc.perform(put("/api/inventory/10")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @DisplayName("POST /api/inventory/{productId}/deduct with valid quantity should deduct stock and return 200 OK")
    void testDeductInventorySuccess() throws Exception {
        InventoryDeductRequest request = new InventoryDeductRequest(15); // current = 50 -> remaining = 35

        mockMvc.perform(post("/api/inventory/10/deduct")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId", is(10)))
                .andExpect(jsonPath("$.availableQuantity", is(35)));
    }

    @Test
    @DisplayName("POST /api/inventory/{productId}/deduct with insufficient stock should return 409 Conflict")
    void testDeductInventoryInsufficientStockConflict() throws Exception {
        InventoryDeductRequest request = new InventoryDeductRequest(100); // current = 50, requested = 100

        mockMvc.perform(post("/api/inventory/10/deduct")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.error", is("Conflict")))
                .andExpect(jsonPath("$.message", containsString("Insufficient stock")));
    }

    @Test
    @DisplayName("GET /api/inventory without Authorization header should return 401 Unauthorized")
    void testGetInventoryWithoutTokenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/inventory")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("GET /api/inventory with invalid JWT should return 401 Unauthorized")
    void testGetInventoryWithInvalidTokenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/inventory")
                        .header("Authorization", "Bearer invalid.fake.token")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("POST /api/inventory with invalid data should return 400 Bad Request")
    void testCreateInventoryValidationFailure() throws Exception {
        InventoryCreateRequest invalidRequest = new InventoryCreateRequest(null, -10);

        mockMvc.perform(post("/api/inventory")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.validationErrors", notNullValue()));
    }
}
