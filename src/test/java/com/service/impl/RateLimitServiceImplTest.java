package com.service.impl;

import com.integration.IntegrationTest;
import com.config.RateLimitProperties.RateLimit;
import com.exception.RateLimitExceededException;
import com.service.RateLimitService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitServiceImplTest extends IntegrationTest {

    @Autowired
    private RateLimitService rateLimitService;

    @Test
    void rejectsCallsBeyondTheMinuteLimit() {
        RateLimit limit = new RateLimit(2, 100);
        rateLimitService.consume("minute", limit);
        rateLimitService.consume("minute", limit);

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> rateLimitService.consume("minute", limit));

        assertTrue(ex.getRetryAfterSeconds() >= 1 && ex.getRetryAfterSeconds() <= 60);
    }

    @Test
    void rejectsCallsBeyondTheHourLimit() {
        RateLimit limit = new RateLimit(100, 2);
        rateLimitService.consume("hour", limit);
        rateLimitService.consume("hour", limit);

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> rateLimitService.consume("hour", limit));

        assertTrue(ex.getRetryAfterSeconds() > 60 && ex.getRetryAfterSeconds() <= 3600);
    }

    @Test
    void countsEachKeySeparately() {
        RateLimit limit = new RateLimit(1, 100);

        assertTrue(rateLimitService.tryConsume("first", limit));
        assertFalse(rateLimitService.tryConsume("first", limit));
        assertTrue(rateLimitService.tryConsume("second", limit));
    }

    @Test
    void allowsCallsWhenRedisIsUnreachable() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration("127.0.0.1", 1),
                LettuceClientConfiguration.builder().commandTimeout(Duration.ofMillis(500)).build());
        factory.afterPropertiesSet();
        factory.start();
        try {
            RateLimitService offline = new RateLimitServiceImpl(new StringRedisTemplate(factory));

            assertDoesNotThrow(() -> offline.consume("offline", new RateLimit(0, 0)));
        } finally {
            factory.destroy();
        }
    }
}
