package com.linko;

import com.config.RateLimitProperties.RateLimit;
import com.exception.RateLimitExceededException;
import com.security.token.RefreshTokenStore;
import com.service.RateLimitService;
import com.service.UrlCache;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@TestConfiguration
class InMemoryStores {

    @Bean
    @Primary
    RefreshTokenStore inMemoryRefreshTokenStore() {
        Map<String, String> tokens = new ConcurrentHashMap<>();
        return new RefreshTokenStore() {
            @Override
            public void save(String familyId, String tokenId, Duration lifetime) {
                tokens.put(familyId, tokenId);
            }

            @Override
            public Optional<String> consume(String familyId) {
                return Optional.ofNullable(tokens.remove(familyId));
            }

            @Override
            public void revoke(String familyId) {
                tokens.remove(familyId);
            }
        };
    }

    @Bean
    @Primary
    UrlCache inMemoryUrlCache() {
        Map<String, Entry> entries = new ConcurrentHashMap<>();
        return new UrlCache() {
            @Override
            public Optional<String> find(String shortCode) {
                return Optional.ofNullable(entries.get(shortCode))
                        .filter(entry -> entry.expiresAt().isAfter(Instant.now()))
                        .map(Entry::url);
            }

            @Override
            public void put(String shortCode, String originalUrl, Duration lifetime) {
                entries.put(shortCode, new Entry(originalUrl, Instant.now().plus(lifetime)));
            }

            @Override
            public void evict(String shortCode) {
                entries.remove(shortCode);
            }
        };
    }

    @Bean
    @Primary
    RateLimitService inMemoryRateLimitService() {
        Map<String, Integer> counts = new ConcurrentHashMap<>();
        return (String key, RateLimit limit) -> {
            if (counts.merge(key, 1, Integer::sum) > limit.requestsPerMinute()) {
                throw new RateLimitExceededException(60);
            }
        };
    }

    private record Entry(String url, Instant expiresAt) {
    }
}
