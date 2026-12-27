package com.service.impl;

import com.service.RateLimitService;
import com.config.RateLimitProperties.RateLimit;
import com.exception.RateLimitExceededException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitServiceImpl implements RateLimitService {
    private static final String KEY_PREFIX = "ratelimit:";

    private static final RedisScript<Long> INCREMENT_WITH_EXPIRY = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    @Override
    public void consume(String key, RateLimit limit) {
        try {
            consumeWindow(KEY_PREFIX + key + ":minute", limit.requestsPerMinute(), Duration.ofMinutes(1));
            consumeWindow(KEY_PREFIX + key + ":hour", limit.requestsPerHour(), Duration.ofHours(1));
        } catch (DataAccessException ex) {
            log.warn("Rate limiting skipped because Redis is unavailable: {}", ex.getMessage());
        }
    }

    private void consumeWindow(String redisKey, int maxRequests, Duration window) {
        Long count = redisTemplate.execute(INCREMENT_WITH_EXPIRY, List.of(redisKey), String.valueOf(window.toMillis()));
        if (count > maxRequests) {
            throw new RateLimitExceededException(Math.max(1, redisTemplate.getExpire(redisKey)));
        }
    }
}
