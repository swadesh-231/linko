package com.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(RateLimit shorten, RateLimit login) {

    public record RateLimit(int requestsPerMinute, int requestsPerHour) {
    }
}
