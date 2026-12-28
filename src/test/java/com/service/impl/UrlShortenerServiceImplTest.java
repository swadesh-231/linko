package com.service.impl;

import com.integration.IntegrationTest;
import com.dto.CreateUrlRequest;
import com.dto.UrlResponse;
import com.entity.UrlData;
import com.exception.ResourceAlreadyExistsException;
import com.exception.ResourceNotFoundException;
import com.repository.UrlRepository;
import com.service.UrlCache;
import com.service.UrlShortenerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlShortenerServiceImplTest extends IntegrationTest {

    @Autowired
    private UrlShortenerService urlShortenerService;

    @Autowired
    private UrlRepository urlRepository;

    @Autowired
    private UrlCache urlCache;

    @Test
    void shortenStoresAndCachesTheLink() {
        UrlResponse response = shorten(uniqueEmail(), null);

        assertEquals("http://localhost:8081/api/v1/" + response.shortCode(), response.shortUrl());
        assertTrue(row(response.shortCode()).isActive());
        assertEquals(Optional.of("https://example.com/service"), urlCache.find(response.shortCode()));
    }

    @Test
    void shortenRejectsATakenAlias() {
        String alias = "s" + UUID.randomUUID().toString().substring(0, 8);
        shorten(uniqueEmail(), alias);

        assertThrows(ResourceAlreadyExistsException.class, () -> shorten(uniqueEmail(), alias));
    }

    @Test
    void resolveFallsBackToTheDatabaseAndCachesTheResult() {
        String code = shorten(uniqueEmail(), null).shortCode();
        urlCache.evict(code);

        assertEquals(Optional.of("https://example.com/service"), urlShortenerService.resolve(code));
        assertEquals(Optional.of("https://example.com/service"), urlCache.find(code));
    }

    @Test
    void onlyTheOwnerCanReadOrDeleteALink() {
        String owner = uniqueEmail();
        String code = shorten(owner, null).shortCode();
        String intruder = uniqueEmail();

        assertThrows(ResourceNotFoundException.class, () -> urlShortenerService.getStats(code, intruder));
        assertThrows(ResourceNotFoundException.class, () -> urlShortenerService.delete(code, intruder));
        assertEquals(code, urlShortenerService.getStats(code, owner).shortCode());

        urlShortenerService.delete(code, owner);

        assertFalse(row(code).isActive());
        assertEquals(Optional.empty(), urlShortenerService.resolve(code));
    }

    @Test
    void expiredLinksDoNotResolveAndAreDeactivated() {
        String code = "e" + UUID.randomUUID().toString().substring(0, 8);
        urlRepository.save(UrlData.builder()
                .originalUrl("https://example.com/expired")
                .shortCode(code)
                .createdAt(Instant.now().minusSeconds(120))
                .expiresAt(Instant.now().minusSeconds(60))
                .createdBy(uniqueEmail())
                .active(true)
                .build());

        assertEquals(Optional.empty(), urlShortenerService.resolve(code));
        assertTrue(urlShortenerService.deactivateExpired() >= 1);
        assertFalse(row(code).isActive());
    }

    private UrlResponse shorten(String owner, String alias) {
        return urlShortenerService.shorten(
                new CreateUrlRequest("https://example.com/service", alias, null), owner);
    }

    private UrlData row(String shortCode) {
        return urlRepository.findAll().stream()
                .filter(urlData -> urlData.getShortCode().equals(shortCode))
                .findFirst()
                .orElseThrow();
    }
}
