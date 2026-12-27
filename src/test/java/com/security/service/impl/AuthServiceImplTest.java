package com.security.service.impl;

import com.IntegrationTest;
import com.dto.AuthTokens;
import com.dto.LoginRequest;
import com.dto.UserRequest;
import com.dto.UserResponse;
import com.entity.User;
import com.exception.InvalidTokenException;
import com.exception.ResourceAlreadyExistsException;
import com.repository.UserRepository;
import com.security.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceImplTest extends IntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registerNormalizesTheEmailAndHashesThePassword() {
        String email = uniqueEmail();

        UserResponse response = register("  " + email.toUpperCase(Locale.ROOT) + " ");

        assertEquals(email, response.email());
        User user = userRepository.findByEmail(email).orElseThrow();
        assertNotEquals(PASSWORD, user.getPassword());
        assertTrue(passwordEncoder.matches(PASSWORD, user.getPassword()));
    }

    @Test
    void registerRejectsAnEmailAlreadyInUse() {
        String email = uniqueEmail();
        register(email);

        assertThrows(ResourceAlreadyExistsException.class,
                () -> register(email.toUpperCase(Locale.ROOT)));
    }

    @Test
    void loginRejectsAWrongPassword() {
        String email = uniqueEmail();
        register(email);

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest(email, "wrong-password")));
    }

    @Test
    void refreshRotatesTheTokenAndReuseEndsTheSession() {
        String first = login().refreshToken();
        String second = authService.refreshToken(first).refreshToken();

        assertNotEquals(first, second);
        assertThrows(InvalidTokenException.class, () -> authService.refreshToken(first));
        assertThrows(InvalidTokenException.class, () -> authService.refreshToken(second));
    }

    @Test
    void logoutEndsTheSession() {
        String refreshToken = login().refreshToken();

        authService.logout(refreshToken);

        assertThrows(InvalidTokenException.class, () -> authService.refreshToken(refreshToken));
    }

    private UserResponse register(String email) {
        return authService.registerUser(new UserRequest("Test User", email, PASSWORD));
    }

    private AuthTokens login() {
        String email = uniqueEmail();
        register(email);
        return authService.login(new LoginRequest(email, PASSWORD));
    }
}
