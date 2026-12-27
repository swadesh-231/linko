package com.security.service.impl;

import com.security.service.AuthService;
import com.dto.AuthTokens;
import com.dto.LoginRequest;
import com.dto.UserRequest;
import com.dto.UserResponse;
import com.entity.User;
import com.exception.InvalidTokenException;
import com.exception.ResourceAlreadyExistsException;
import com.mapper.UserMapper;
import com.repository.UserRepository;
import com.security.jwt.JwtService;
import com.security.jwt.RefreshTokenClaims;
import com.security.token.RefreshTokenStore;
import com.security.user.CustomUserDetails;
import com.security.user.CustomUserDetailsService;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final CustomUserDetailsService customUserDetailsService;
    private final RefreshTokenStore refreshTokenStore;

    @Override
    public UserResponse registerUser(UserRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ResourceAlreadyExistsException("User", "email", email);
        }
        User user = User.builder()
                .name(request.name().trim())
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .build();
        try {
            return userMapper.toResponse(userRepository.save(user));
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceAlreadyExistsException("User", "email", email);
        }
    }

    @Override
    public AuthTokens login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizeEmail(request.email()), request.password()));
        User user = ((CustomUserDetails) authentication.getPrincipal()).user();
        return issueTokens(user, UUID.randomUUID().toString());
    }

    @Override
    public AuthTokens refreshToken(String refreshToken) {
        RefreshTokenClaims claims = parseRefreshToken(refreshToken);
        String currentTokenId = refreshTokenStore.consume(claims.familyId())
                .orElseThrow(() -> new InvalidTokenException("refresh", "it has been revoked"));
        if (!currentTokenId.equals(claims.tokenId())) {
            throw new InvalidTokenException("refresh", "it has already been used");
        }
        CustomUserDetails userDetails =
                (CustomUserDetails) customUserDetailsService.loadUserByUsername(claims.email());
        return issueTokens(userDetails.user(), claims.familyId());
    }

    @Override
    public void logout(String refreshToken) {
        refreshTokenStore.revoke(parseRefreshToken(refreshToken).familyId());
    }

    private AuthTokens issueTokens(User user, String familyId) {
        String tokenId = UUID.randomUUID().toString();
        refreshTokenStore.save(familyId, tokenId, jwtService.getRefreshLifetime());
        return new AuthTokens(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user, familyId, tokenId));
    }

    private RefreshTokenClaims parseRefreshToken(String refreshToken) {
        try {
            return jwtService.parseRefreshToken(refreshToken);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("refresh", "it is invalid or expired");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
