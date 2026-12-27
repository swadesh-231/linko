package com.service;

import com.config.RateLimitProperties.RateLimit;
import com.exception.RateLimitExceededException;

public interface RateLimitService {
    void consume(String key, RateLimit limit);

    default boolean tryConsume(String key, RateLimit limit) {
        try {
            consume(key, limit);
            return true;
        } catch (RateLimitExceededException ex) {
            return false;
        }
    }
}
