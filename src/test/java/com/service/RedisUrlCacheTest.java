package com.service;

import com.integration.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedisUrlCacheTest extends IntegrationTest {

    @Autowired
    private UrlCache urlCache;

    @Test
    void returnsAStoredUrlUntilItIsEvicted() {
        urlCache.put("cached1", "https://example.com/cached", Duration.ofMinutes(1));
        assertEquals(Optional.of("https://example.com/cached"), urlCache.find("cached1"));

        urlCache.evict("cached1");

        assertEquals(Optional.empty(), urlCache.find("cached1"));
    }

    @Test
    void forgetsAUrlWhenItsLifetimeEnds() throws Exception {
        urlCache.put("cached2", "https://example.com/brief", Duration.ofMillis(100));

        Thread.sleep(300);

        assertEquals(Optional.empty(), urlCache.find("cached2"));
    }
}
