package com.quickcart.user.controller;

import com.quickcart.user.config.UserPrincipal;
import com.quickcart.user.dto.UserResponse;
import com.quickcart.user.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller exposing protected user profile endpoints.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable("id") Long id, Authentication authentication) {
        UserPrincipal principal = null;
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            principal = p;
        }
        UserResponse response = userService.getUserById(id, principal);
        return ResponseEntity.ok(response);
    }
}
