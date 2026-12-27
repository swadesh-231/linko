package com.security.jwt;

import com.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    private static final String FAMILY_CLAIM = "fam";

    private final SecretKey accessKey;
    private final Duration accessLifetime;
    private final SecretKey refreshKey;
    private final Duration refreshLifetime;

    public JwtService(
            @Value("${app.jwt.access-token.secret-key}") String accessSecret,
            @Value("${app.jwt.access-token.expiration}") long accessExpiration,
            @Value("${app.jwt.refresh-token.secret-key}") String refreshSecret,
            @Value("${app.jwt.refresh-token.expiration}") long refreshExpiration
    ) {
        if (accessSecret.equals(refreshSecret)) {
            throw new IllegalStateException("Access and refresh token secrets must be different");
        }
        this.accessKey = toKey(accessSecret);
        this.accessLifetime = Duration.ofMillis(accessExpiration);
        this.refreshKey = toKey(refreshSecret);
        this.refreshLifetime = Duration.ofMillis(refreshExpiration);
    }

    public String generateAccessToken(User user) {
        return tokenBuilder(user, accessLifetime)
                .signWith(accessKey)
                .compact();
    }

    public String generateRefreshToken(User user, String familyId, String tokenId) {
        return tokenBuilder(user, refreshLifetime)
                .id(tokenId)
                .claim(FAMILY_CLAIM, familyId)
                .signWith(refreshKey)
                .compact();
    }

    public String getUsernameFromAccessToken(String token) {
        return getClaims(token, accessKey).getSubject();
    }

    public RefreshTokenClaims parseRefreshToken(String token) {
        Claims claims = getClaims(token, refreshKey);
        String familyId = claims.get(FAMILY_CLAIM, String.class);
        if (familyId == null || claims.getId() == null) {
            throw new MalformedJwtException("Refresh token is missing required claims");
        }
        return new RefreshTokenClaims(claims.getSubject(), familyId, claims.getId());
    }

    public Duration getRefreshLifetime() {
        return refreshLifetime;
    }

    private JwtBuilder tokenBuilder(User user, Duration lifetime) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(lifetime)));
    }

    private Claims getClaims(String token, SecretKey key) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey toKey(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
