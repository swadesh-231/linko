package com.dto;

import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Builder
public record UrlAnalyticsResponse(

        String shortCode,
        String originalUrl,
        long totalClicks,
        Instant createdAt,
        Instant expiresAt,
        List<ClickEventResponse> recentClicks,
        Map<String, Long> clicksByReferrer,
        Map<String, Long> clicksByHour,
        Map<String, Long> clicksByDay

) {}
