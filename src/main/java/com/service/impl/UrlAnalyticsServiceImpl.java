package com.service.impl;

import com.service.UrlAnalyticsService;
import com.dto.UrlAnalyticsResponse;
import com.entity.ClickEvent;
import com.entity.UrlData;
import com.exception.ResourceNotFoundException;
import com.mapper.UrlMapper;
import com.repository.ClickEventRepository;
import com.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UrlAnalyticsServiceImpl implements UrlAnalyticsService {
    private static final int RECENT_CLICK_LIMIT = 10;

    private final UrlRepository urlRepository;
    private final ClickEventRepository clickEventRepository;
    private final UrlMapper urlMapper;

    @Override
    @Transactional
    public void recordClick(String shortCode, String ipAddress, String userAgent, String referrer) {
        urlRepository.incrementClickCount(shortCode);
        clickEventRepository.save(ClickEvent.builder()
                .shortCode(shortCode)
                .timestamp(Instant.now())
                .ipAddress(ipAddress)
                .userAgent(truncate(userAgent, 512))
                .referrer(truncate(referrer, 2048))
                .build());
    }

    @Override
    public UrlAnalyticsResponse getAnalytics(String shortCode, String ownerEmail) {
        UrlData urlData = urlRepository.findByShortCodeAndCreatedBy(shortCode, ownerEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Short URL", shortCode));
        List<ClickEvent> clicks = clickEventRepository.findByShortCodeOrderByTimestampDesc(shortCode);
        return UrlAnalyticsResponse.builder()
                .shortCode(shortCode)
                .originalUrl(urlData.getOriginalUrl())
                .totalClicks(urlData.getClickCount())
                .createdAt(urlData.getCreatedAt())
                .expiresAt(urlData.getExpiresAt())
                .recentClicks(clicks.stream()
                        .limit(RECENT_CLICK_LIMIT)
                        .map(urlMapper::toClickResponse)
                        .toList())
                .clicksByReferrer(countBy(clicks, ClickEvent::getReferrer))
                .clicksByHour(countBy(clicks, click -> click.getTimestamp().atZone(ZoneOffset.UTC).getHour() + ":00"))
                .clicksByDay(countBy(clicks, click -> click.getTimestamp().atZone(ZoneOffset.UTC).toLocalDate().toString()))
                .build();
    }

    private Map<String, Long> countBy(List<ClickEvent> clicks, Function<ClickEvent, String> classifier) {
        return clicks.stream()
                .map(classifier)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    private String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
