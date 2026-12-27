package com.service;

import com.config.RateLimitProperties.RateLimit;

public interface RateLimitService {
    void consume(String key, RateLimit limit);
}
