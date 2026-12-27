package com.security.jwt;

public record RefreshTokenClaims(String email, String familyId, String tokenId) {
}
