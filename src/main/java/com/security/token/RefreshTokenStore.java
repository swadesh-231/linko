package com.security.token;

import java.time.Duration;
import java.util.Optional;

public interface RefreshTokenStore {
    void save(String familyId, String tokenId, Duration lifetime);

    Optional<String> consume(String familyId);

    void revoke(String familyId);
}
