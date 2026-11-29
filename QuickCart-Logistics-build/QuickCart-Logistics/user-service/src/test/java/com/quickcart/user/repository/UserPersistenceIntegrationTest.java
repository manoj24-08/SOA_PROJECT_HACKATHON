package com.quickcart.user.repository;

import com.quickcart.user.entity.Role;
import com.quickcart.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@DisplayName("User Service - JPA Persistence & Constraint Verification Tests")
class UserPersistenceIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist and retrieve User entity with all fields")
    void testSaveAndRetrieveUser() {
        User user = User.builder()
                .name("Alice Smith")
                .email("alice.smith@quickcart.com")
                .password("$2a$10$hashedPasswordHere")
                .role(Role.CUSTOMER)
                .build();

        User savedUser = userRepository.save(user);
        assertThat(savedUser.getId()).isNotNull();

        Optional<User> found = userRepository.findById(savedUser.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Alice Smith");
        assertThat(found.get().getEmail()).isEqualTo("alice.smith@quickcart.com");
        assertThat(found.get().getRole()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    @DisplayName("Should query user by email and verify existence check")
    void testFindByEmailAndExistsByEmail() {
        User user = User.builder()
                .name("Bob Jones")
                .email("bob.jones@quickcart.com")
                .password("$2a$10$hashedPasswordHere")
                .role(Role.ADMIN)
                .build();
        userRepository.save(user);

        Optional<User> byEmail = userRepository.findByEmail("bob.jones@quickcart.com");
        assertThat(byEmail).isPresent();
        assertThat(byEmail.get().getRole()).isEqualTo(Role.ADMIN);

        assertThat(userRepository.existsByEmail("bob.jones@quickcart.com")).isTrue();
        assertThat(userRepository.existsByEmail("nonexistent@quickcart.com")).isFalse();
    }

    @Test
    @DisplayName("Should enforce unique email constraint at database level")
    void testUniqueEmailConstraintViolation() {
        User user1 = User.builder()
                .name("User One")
                .email("duplicate@quickcart.com")
                .password("secret1")
                .role(Role.CUSTOMER)
                .build();
        userRepository.saveAndFlush(user1);

        User user2 = User.builder()
                .name("User Two")
                .email("duplicate@quickcart.com")
                .password("secret2")
                .role(Role.CUSTOMER)
                .build();

        assertThrows(Exception.class, () -> {
            userRepository.saveAndFlush(user2);
        });
    }
}
