package com.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(RateLimit shorten, RateLimit login, RateLimit register, RateLimit refresh,
                                  RateLimit click) {

    public record RateLimit(int requestsPerMinute, int requestsPerHour) {
    }
}
