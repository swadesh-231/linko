package com.controller;

import com.config.RateLimitProperties;
import com.dto.AuthTokens;
import com.dto.LoginRequest;
import com.dto.RefreshTokenRequest;
import com.dto.UserRequest;
import com.dto.UserResponse;
import com.security.service.AuthService;
import com.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {
    private final AuthService authService;
    private final RateLimitService rateLimitService;
    private final RateLimitProperties rateLimits;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody UserRequest request, HttpServletRequest httpRequest) {
        rateLimitService.consume("register:" + httpRequest.getRemoteAddr(), rateLimits.register());
        return authService.registerUser(request);
    }

    @PostMapping("/login")
    public AuthTokens login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        rateLimitService.consume("login:" + httpRequest.getRemoteAddr(), rateLimits.login());
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthTokens refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
        rateLimitService.consume("refresh:" + httpRequest.getRemoteAddr(), rateLimits.refresh());
        return authService.refreshToken(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
    }
}
