package com.service;

import com.dto.CreateUrlRequest;
import com.dto.UrlResponse;

import java.util.Optional;

public interface UrlShortenerService {
    UrlResponse shorten(CreateUrlRequest request, String ownerEmail);

    Optional<String> resolve(String shortCode);

    UrlResponse getStats(String shortCode, String ownerEmail);

    void delete(String shortCode, String ownerEmail);

    int deactivateExpired();
}
