package com.quickcart.user.service;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service managing user registration, authentication, and profile lookup.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    /**
     * Registers a new customer account.
     * Public registration enforces CUSTOMER role to prevent privilege escalation.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail().toLowerCase().trim())) {
            throw new DuplicateEmailException("Email is already registered: " + request.getEmail());
        }

        // Enforce safe default role: Public registration cannot create ADMIN accounts
        Role assignedRole = Role.CUSTOMER;

        User user = User.builder()
                .name(request.getName().trim())
                .email(request.getEmail().toLowerCase().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(assignedRole)
                .build();

        User savedUser = userRepository.save(user);
        log.info("Registered new user with ID: {} and email: {}", savedUser.getId(), savedUser.getEmail());

        return mapToUserResponse(savedUser);
    }

    /**
     * Authenticates user credentials and generates a stateless JWT.
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().toLowerCase().trim();

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtUtil.generateToken(user);
        log.info("User authenticated successfully: {}", user.getEmail());

        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .expiresIn(jwtUtil.getExpirationDurationMs())
                .build();
    }

    /**
     * Retrieves user profile by ID, verifying that the caller is the account owner or an ADMIN.
     */
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id, UserPrincipal principal) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        // Authorization check: User can view only their own record, unless caller is ADMIN
        if (principal == null || (!principal.getUserId().equals(id) && principal.getRole() != Role.ADMIN)) {
            throw new UnauthorizedAccessException("Access denied: You are not authorized to view this user profile");
        }

        return mapToUserResponse(user);
    }

    private UserResponse mapToUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }
}
