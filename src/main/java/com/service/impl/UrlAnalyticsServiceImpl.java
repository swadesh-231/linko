package com.service.impl;

import com.service.UrlAnalyticsService;
import com.dto.UrlAnalyticsResponse;
import com.entity.ClickEvent;
import com.entity.UrlData;
import com.exception.ResourceNotFoundException;
import com.mapper.UrlMapper;
import com.repository.ClickCount;
import com.repository.ClickEventRepository;
import com.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UrlAnalyticsServiceImpl implements UrlAnalyticsService {
    private static final int RECENT_CLICK_LIMIT = 10;
    private static final int TOP_REFERRER_LIMIT = 20;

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
        List<ClickEvent> recentClicks = clickEventRepository
                .findByShortCodeOrderByTimestampDesc(shortCode, Limit.of(RECENT_CLICK_LIMIT));
        return UrlAnalyticsResponse.builder()
                .shortCode(shortCode)
                .originalUrl(urlData.getOriginalUrl())
                .totalClicks(urlData.getClickCount())
                .createdAt(urlData.getCreatedAt())
                .expiresAt(urlData.getExpiresAt())
                .recentClicks(recentClicks.stream()
                        .map(urlMapper::toClickResponse)
                        .toList())
                .clicksByReferrer(toMap(
                        clickEventRepository.countByReferrer(shortCode, Limit.of(TOP_REFERRER_LIMIT)),
                        UnaryOperator.identity()))
                .clicksByHour(toMap(clickEventRepository.countByUtcHour(shortCode), hour -> hour + ":00"))
                .clicksByDay(toMap(clickEventRepository.countByUtcDay(shortCode), UnaryOperator.identity()))
                .build();
    }

    private Map<String, Long> toMap(List<ClickCount> counts, UnaryOperator<String> toKey) {
        return counts.stream()
                .collect(Collectors.toMap(count -> toKey.apply(count.getLabel()), ClickCount::getTotal));
    }

    private String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
