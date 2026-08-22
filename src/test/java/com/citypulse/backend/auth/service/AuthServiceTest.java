package com.citypulse.backend.auth.service;

import com.citypulse.backend.auth.dto.LoginRequest;
import com.citypulse.backend.auth.dto.RegisterRequest;
import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.entity.UserRole;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.common.exception.DuplicateEmailException;
import com.citypulse.backend.common.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    private static final String SECRET = "test-jwt-secret-key-for-unit-tests-must-be-at-least-64-characters-long-so-here-it-is";

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4); // low strength for fast tests
        jwtService = new JwtService(SECRET, 900000, 604800000);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void shouldRegisterNewCitizen() {
        RegisterRequest request = new RegisterRequest("Test User", "test@example.com", "+911234567890", "password123");

        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        var response = authService.register(request);

        assertNotNull(response.userId());
        assertEquals("Test User", response.name());
        assertEquals("test@example.com", response.email());
        assertEquals("CITIZEN", response.role());
    }

    @Test
    void shouldRejectDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Test", "dup@example.com", null, "password123");
        when(userRepository.existsByEmail("dup@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> authService.register(request));
    }

    @Test
    void shouldLoginWithValidCredentials() {
        String email = "test@example.com";
        String rawPassword = "password123";

        User user = new User("Test User", email, null, passwordEncoder.encode(rawPassword), UserRole.CITIZEN);
        user.setId(UUID.randomUUID());

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));

        var response = authService.login(new LoginRequest(email, rawPassword));

        assertNotNull(response.accessToken());
        assertNotNull(response.refreshToken());
        assertEquals(user.getId(), response.user().userId());
        assertEquals("CITIZEN", response.user().role());
    }

    @Test
    void shouldRejectInvalidPassword() {
        String email = "test@example.com";
        User user = new User("Test", email, null, passwordEncoder.encode("correct"), UserRole.CITIZEN);
        user.setId(UUID.randomUUID());

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest(email, "wrong")));
    }

    @Test
    void shouldRejectNonexistentEmail() {
        when(userRepository.findByEmail("noone@example.com")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("noone@example.com", "password")));
    }
}
