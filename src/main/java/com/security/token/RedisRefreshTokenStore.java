package com.security.token;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class RedisRefreshTokenStore implements RefreshTokenStore {
    private static final String KEY_PREFIX = "refresh:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void save(String familyId, String tokenId, Duration lifetime) {
        redisTemplate.opsForValue().set(KEY_PREFIX + familyId, tokenId, lifetime);
    }

    @Override
    public Optional<String> consume(String familyId) {
        return Optional.ofNullable(redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + familyId));
    }

    @Override
    public void revoke(String familyId) {
        redisTemplate.delete(KEY_PREFIX + familyId);
    }
}
