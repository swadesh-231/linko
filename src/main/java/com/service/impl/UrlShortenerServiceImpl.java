package com.service.impl;

import com.service.ShortCodeGenerator;
import com.service.UrlCache;
import com.service.UrlShortenerService;
import com.dto.CreateUrlRequest;
import com.dto.UrlResponse;
import com.entity.UrlData;
import com.exception.ResourceAlreadyExistsException;
import com.exception.ResourceNotFoundException;
import com.mapper.UrlMapper;
import com.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class UrlShortenerServiceImpl implements UrlShortenerService {
    private static final Set<String> RESERVED_ALIASES = Set.of("actuator", "error", "health");

    private final UrlRepository urlRepository;
    private final UrlMapper urlMapper;
    private final UrlCache urlCache;
    private final ShortCodeGenerator shortCodeGenerator;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.short-code.max-attempts}")
    private int maxGenerationAttempts;

    @Value("${app.cache.ttl-minutes}")
    private int cacheTtlMinutes;

    @Override
    public UrlResponse shorten(CreateUrlRequest request, String ownerEmail) {
        String shortCode = request.customAlias() == null
                ? generateUniqueShortCode()
                : requireAvailable(request.customAlias());
        UrlData urlData = UrlData.builder()
                .originalUrl(request.originalUrl())
                .shortCode(shortCode)
                .createdAt(Instant.now())
                .expiresAt(request.expiresAt())
                .createdBy(ownerEmail)
                .active(true)
                .build();
        save(urlData);
        cache(urlData);
        log.info("Created short URL {}", shortCode);
        return toResponse(urlData);
    }

    @Override
    public Optional<String> resolve(String shortCode) {
        return urlCache.find(shortCode).or(() -> resolveFromDatabase(shortCode));
    }

    @Override
    public UrlResponse getStats(String shortCode, String ownerEmail) {
        return urlRepository.findByShortCodeAndCreatedBy(shortCode, ownerEmail)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL", shortCode));
    }

    @Override
    public void delete(String shortCode, String ownerEmail) {
        if (urlRepository.deactivate(shortCode, ownerEmail) == 0) {
            throw new ResourceNotFoundException("Short URL", shortCode);
        }
        urlCache.evict(shortCode);
        log.info("Deleted short URL {}", shortCode);
    }

    @Override
    public int deactivateExpired() {
        return urlRepository.deactivateExpired(Instant.now());
    }

    private Optional<String> resolveFromDatabase(String shortCode) {
        return urlRepository.findByShortCodeAndActiveTrue(shortCode)
                .filter(urlData -> !urlData.isExpiredAt(Instant.now()))
                .map(urlData -> {
                    cache(urlData);
                    return urlData.getOriginalUrl();
                });
    }

    private String requireAvailable(String alias) {
        if (RESERVED_ALIASES.contains(alias) || urlRepository.existsByShortCode(alias)) {
            throw new ResourceAlreadyExistsException("Short URL", "alias", alias);
        }
        return alias;
    }

    private String generateUniqueShortCode() {
        return Stream.generate(shortCodeGenerator::generate)
                .limit(maxGenerationAttempts)
                .filter(code -> !urlRepository.existsByShortCode(code))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Failed to generate a unique short code"));
    }

    private void save(UrlData urlData) {
        try {
            urlRepository.save(urlData);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceAlreadyExistsException("Short URL", "alias", urlData.getShortCode());
        }
    }

    private void cache(UrlData urlData) {
        Duration lifetime = Duration.ofMinutes(cacheTtlMinutes);
        if (urlData.getExpiresAt() != null) {
            Duration untilExpiry = Duration.between(Instant.now(), urlData.getExpiresAt());
            lifetime = untilExpiry.compareTo(lifetime) < 0 ? untilExpiry : lifetime;
        }
        if (lifetime.toMillis() > 0) {
            urlCache.put(urlData.getShortCode(), urlData.getOriginalUrl(), lifetime);
        }
    }

    private UrlResponse toResponse(UrlData urlData) {
        return urlMapper.toUrlResponse(urlData, StringUtils.trimTrailingCharacter(baseUrl, '/') + "/" + urlData.getShortCode());
    }
}
