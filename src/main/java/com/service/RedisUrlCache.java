package com.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisUrlCache implements UrlCache {
    private static final String KEY_PREFIX = "url:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public Optional<String> find(String shortCode) {
        try {
            return Optional.ofNullable(redisTemplate.opsForValue().get(KEY_PREFIX + shortCode));
        } catch (DataAccessException ex) {
            log.warn("Failed to read cached URL for {}: {}", shortCode, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void put(String shortCode, String originalUrl, Duration lifetime) {
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + shortCode, originalUrl, lifetime);
        } catch (DataAccessException ex) {
            log.warn("Failed to cache URL for {}: {}", shortCode, ex.getMessage());
        }
    }

    @Override
    public void evict(String shortCode) {
        try {
            redisTemplate.delete(KEY_PREFIX + shortCode);
        } catch (DataAccessException ex) {
            log.warn("Failed to evict cached URL for {}: {}", shortCode, ex.getMessage());
        }
    }
}
