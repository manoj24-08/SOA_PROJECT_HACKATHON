package com.quickcart.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickcart.user.config.JwtUtil;
import com.quickcart.user.entity.Role;
import com.quickcart.user.entity.User;
import com.quickcart.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private User customerUser1;
    private User customerUser2;
    private User adminUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();

        customerUser1 = userRepository.save(User.builder()
                .name("David Miller")
                .email("david@quickcart.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.CUSTOMER)
                .build());

        customerUser2 = userRepository.save(User.builder()
                .name("Emma Watson")
                .email("emma@quickcart.com")
                .password(passwordEncoder.encode("Password456"))
                .role(Role.CUSTOMER)
                .build());

        adminUser = userRepository.save(User.builder()
                .name("System Administrator")
                .email("admin@quickcart.com")
                .password(passwordEncoder.encode("AdminSecret123"))
                .role(Role.ADMIN)
                .build());
    }

    @Test
    @DisplayName("Integration: GET /api/users/{id} without Authorization header should return 401 Unauthorized")
    void testGetProfileWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users/" + customerUser1.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    @DisplayName("Integration: GET /api/users/{id} with invalid JWT should return 401 Unauthorized")
    void testGetProfileWithInvalidToken() throws Exception {
        mockMvc.perform(get("/api/users/" + customerUser1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    @DisplayName("Integration: GET /api/users/{id} by account owner should return 200 OK and user profile")
    void testGetProfileByOwner() throws Exception {
        String token = jwtUtil.generateToken(customerUser1);

        mockMvc.perform(get("/api/users/" + customerUser1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(customerUser1.getId().intValue())))
                .andExpect(jsonPath("$.name", is("David Miller")))
                .andExpect(jsonPath("$.email", is("david@quickcart.com")))
                .andExpect(jsonPath("$.role", is("CUSTOMER")))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("Integration: GET /api/users/{id} by different customer should return 403 Forbidden")
    void testGetProfileByOtherCustomerForbidden() throws Exception {
        String tokenUser2 = jwtUtil.generateToken(customerUser2);

        // User2 trying to view User1's profile
        mockMvc.perform(get("/api/users/" + customerUser1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenUser2))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @DisplayName("Integration: GET /api/users/{id} by ADMIN should return 200 OK for any user")
    void testGetProfileByAdmin() throws Exception {
        String adminToken = jwtUtil.generateToken(adminUser);

        // Admin viewing customerUser1's profile
        mockMvc.perform(get("/api/users/" + customerUser1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(customerUser1.getId().intValue())))
                .andExpect(jsonPath("$.name", is("David Miller")))
                .andExpect(jsonPath("$.email", is("david@quickcart.com")))
                .andExpect(jsonPath("$.role", is("CUSTOMER")))
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}
