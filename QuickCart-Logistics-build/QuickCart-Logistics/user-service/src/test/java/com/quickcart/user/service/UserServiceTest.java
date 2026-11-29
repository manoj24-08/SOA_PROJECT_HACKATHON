package com.quickcart.user.service;

import com.quickcart.user.config.JwtProperties;
import com.quickcart.user.config.JwtUtil;
import com.quickcart.user.config.UserPrincipal;
import com.quickcart.user.dto.AuthResponse;
import com.quickcart.user.dto.LoginRequest;
import com.quickcart.user.dto.RegisterRequest;
import com.quickcart.user.dto.UserResponse;
import com.quickcart.user.entity.Role;
import com.quickcart.user.entity.User;
import com.quickcart.user.exception.DuplicateEmailException;
import com.quickcart.user.exception.InvalidCredentialsException;
import com.quickcart.user.exception.ResourceNotFoundException;
import com.quickcart.user.exception.UnauthorizedAccessException;
import com.quickcart.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private JwtUtil jwtUtil;
    private UserService userService;

    private User sampleUser;
    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("UnitTestingJwtSecretKeyMustBeVerySecureAndLongEnoughForHS256Algorithm!");
        jwtProperties.setExpirationMs(86400000L);
        jwtUtil = new JwtUtil(jwtProperties);

        userService = new UserService(userRepository, passwordEncoder, jwtUtil);

        sampleUser = User.builder()
                .id(1L)
                .name("Alice Smith")
                .email("alice@quickcart.com")
                .password("$2a$10$encryptedPasswordHash")
                .role(Role.CUSTOMER)
                .build();

        registerRequest = RegisterRequest.builder()
                .name("Alice Smith")
                .email("alice@quickcart.com")
                .password("SecurePass123")
                .role(Role.CUSTOMER)
                .build();

        loginRequest = LoginRequest.builder()
                .email("alice@quickcart.com")
                .password("SecurePass123")
                .build();
    }

    @Test
    @DisplayName("Should successfully register a new user and BCrypt hash password")
    void testRegisterSuccess() {
        when(userRepository.existsByEmail("alice@quickcart.com")).thenReturn(false);
        when(passwordEncoder.encode("SecurePass123")).thenReturn("$2a$10$encryptedPasswordHash");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        UserResponse response = userService.register(registerRequest);

        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("Alice Smith", response.getName());
        assertEquals("alice@quickcart.com", response.getEmail());
        assertEquals(Role.CUSTOMER, response.getRole());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals("$2a$10$encryptedPasswordHash", userCaptor.getValue().getPassword());
    }

    @Test
    @DisplayName("Should reject duplicate email registration with DuplicateEmailException")
    void testRegisterDuplicateEmail() {
        when(userRepository.existsByEmail("alice@quickcart.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> userService.register(registerRequest));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should enforce safe default role (CUSTOMER) on registration even if request submits ADMIN")
    void testRegisterEnforcesCustomerRole() {
        RegisterRequest adminAttempt = RegisterRequest.builder()
                .name("Attacker")
                .email("attacker@quickcart.com")
                .password("Password123")
                .role(Role.ADMIN)
                .build();

        when(userRepository.existsByEmail("attacker@quickcart.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(2L);
            return u;
        });

        UserResponse response = userService.register(adminAttempt);

        assertEquals(Role.CUSTOMER, response.getRole());
    }

    @Test
    @DisplayName("Should successfully authenticate valid credentials and generate JWT")
    void testLoginSuccess() {
        when(userRepository.findByEmail("alice@quickcart.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("SecurePass123", sampleUser.getPassword())).thenReturn(true);

        AuthResponse authResponse = userService.login(loginRequest);

        assertNotNull(authResponse);
        assertNotNull(authResponse.getToken());
        assertTrue(jwtUtil.validateToken(authResponse.getToken()));
        assertEquals("Bearer", authResponse.getTokenType());
        assertEquals(1L, authResponse.getUserId());
        assertEquals("alice@quickcart.com", authResponse.getEmail());
        assertEquals(Role.CUSTOMER, authResponse.getRole());
    }

    @Test
    @DisplayName("Should reject login with incorrect password")
    void testLoginInvalidPassword() {
        when(userRepository.findByEmail("alice@quickcart.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("WrongPassword", sampleUser.getPassword())).thenReturn(false);

        LoginRequest badRequest = LoginRequest.builder()
                .email("alice@quickcart.com")
                .password("WrongPassword")
                .build();

        assertThrows(InvalidCredentialsException.class, () -> userService.login(badRequest));
    }

    @Test
    @DisplayName("Should reject login with non-existent email")
    void testLoginNonExistentEmail() {
        when(userRepository.findByEmail("nonexistent@quickcart.com")).thenReturn(Optional.empty());

        LoginRequest badRequest = LoginRequest.builder()
                .email("nonexistent@quickcart.com")
                .password("Password123")
                .build();

        assertThrows(InvalidCredentialsException.class, () -> userService.login(badRequest));
    }

    @Test
    @DisplayName("Should allow user to access their own profile by ID")
    void testGetUserByIdOwner() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        UserPrincipal ownerPrincipal = new UserPrincipal(1L, "alice@quickcart.com", Role.CUSTOMER);

        UserResponse response = userService.getUserById(1L, ownerPrincipal);

        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("Alice Smith", response.getName());
    }

    @Test
    @DisplayName("Should allow ADMIN to access any user profile by ID")
    void testGetUserByIdAdmin() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        UserPrincipal adminPrincipal = new UserPrincipal(999L, "admin@quickcart.com", Role.ADMIN);

        UserResponse response = userService.getUserById(1L, adminPrincipal);

        assertNotNull(response);
        assertEquals(1L, response.getId());
    }

    @Test
    @DisplayName("Should reject user attempting to access another user's profile")
    void testGetUserByIdUnauthorized() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        UserPrincipal otherUserPrincipal = new UserPrincipal(2L, "other@quickcart.com", Role.CUSTOMER);

        assertThrows(UnauthorizedAccessException.class, () -> userService.getUserById(1L, otherUserPrincipal));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user ID does not exist")
    void testGetUserByIdNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        UserPrincipal adminPrincipal = new UserPrincipal(999L, "admin@quickcart.com", Role.ADMIN);

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(99L, adminPrincipal));
    }
}
