package com.service;

import java.time.Duration;
import java.util.Optional;

public interface UrlCache {
    Optional<String> find(String shortCode);

    void put(String shortCode, String originalUrl, Duration lifetime);

    void evict(String shortCode);
}
