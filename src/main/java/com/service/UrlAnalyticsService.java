package com.service;

import com.dto.UrlAnalyticsResponse;

public interface UrlAnalyticsService {
    void recordClick(String shortCode, String ipAddress, String userAgent, String referrer);

    UrlAnalyticsResponse getAnalytics(String shortCode, String ownerEmail);
}
