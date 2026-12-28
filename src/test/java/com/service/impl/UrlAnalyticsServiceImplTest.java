package com.service.impl;

import com.integration.IntegrationTest;
import com.dto.CreateUrlRequest;
import com.dto.UrlAnalyticsResponse;
import com.entity.ClickEvent;
import com.exception.ResourceNotFoundException;
import com.repository.ClickEventRepository;
import com.service.UrlAnalyticsService;
import com.service.UrlShortenerService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UrlAnalyticsServiceImplTest extends IntegrationTest {

    @Autowired
    private UrlAnalyticsService urlAnalyticsService;

    @Autowired
    private UrlShortenerService urlShortenerService;

    @Autowired
    private ClickEventRepository clickEventRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void recordClickCountsAndStoresTheClick() {
        String owner = uniqueEmail();
        String code = shorten(owner);

        urlAnalyticsService.recordClick(code, "10.1.1.1", "a".repeat(600), "https://ref.example.com");

        UrlAnalyticsResponse analytics = urlAnalyticsService.getAnalytics(code, owner);
        assertEquals(1, analytics.totalClicks());
        assertEquals(512, analytics.recentClicks().getFirst().userAgent().length());
        assertEquals(Map.of("https://ref.example.com", 1L), analytics.clicksByReferrer());
    }

    @Test
    void analyticsAreHiddenFromOtherUsers() {
        String code = shorten(uniqueEmail());

        assertThrows(ResourceNotFoundException.class,
                () -> urlAnalyticsService.getAnalytics(code, uniqueEmail()));
    }

    @Test
    void analyticsGroupClicksByUtcHourAndDay() {
        String owner = uniqueEmail();
        String code = shorten(owner);
        clickEventRepository.saveAll(List.of(
                click(code, "2026-01-01T23:30:00Z", "https://ref.example.com"),
                click(code, "2026-01-01T23:45:00Z", "https://ref.example.com"),
                click(code, "2026-01-02T09:05:00Z", null)));

        UrlAnalyticsResponse analytics = urlAnalyticsService.getAnalytics(code, owner);

        assertEquals(Map.of("23:00", 2L, "9:00", 1L), analytics.clicksByHour());
        assertEquals(Map.of("2026-01-01", 2L, "2026-01-02", 1L), analytics.clicksByDay());
        assertEquals(Map.of("https://ref.example.com", 2L), analytics.clicksByReferrer());
        assertEquals(Instant.parse("2026-01-02T09:05:00Z"), analytics.recentClicks().getFirst().timestamp());
    }

    @Test
    void analyticsKeepOnlyTheTopTwentyReferrers() {
        String owner = uniqueEmail();
        String code = shorten(owner);
        List<ClickEvent> clicks = new ArrayList<>();
        IntStream.range(0, 25).forEach(index ->
                clicks.add(click(code, "2026-01-01T00:00:00Z", "https://ref" + index + ".example.com")));
        clicks.add(click(code, "2026-01-01T00:00:00Z", "https://ref24.example.com"));
        clickEventRepository.saveAll(clicks);

        Map<String, Long> referrers = urlAnalyticsService.getAnalytics(code, owner).clicksByReferrer();

        assertEquals(20, referrers.size());
        assertEquals(2L, referrers.get("https://ref24.example.com"));
    }

    @Test
    void analyticsLoadOnlyTheRecentClicks() {
        String owner = uniqueEmail();
        String code = shorten(owner);
        clickEventRepository.saveAll(IntStream.range(0, 50)
                .mapToObj(index -> click(code, "2026-01-01T00:00:00Z", null))
                .toList());
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        assertEquals(10, urlAnalyticsService.getAnalytics(code, owner).recentClicks().size());

        assertEquals(10, statistics.getEntityStatistics(ClickEvent.class.getName()).getLoadCount());
        statistics.setStatisticsEnabled(false);
    }

    private String shorten(String owner) {
        return urlShortenerService.shorten(
                new CreateUrlRequest("https://example.com/analytics", null, null), owner).shortCode();
    }

    private ClickEvent click(String shortCode, String timestamp, String referrer) {
        return ClickEvent.builder()
                .shortCode(shortCode)
                .timestamp(Instant.parse(timestamp))
                .referrer(referrer)
                .build();
    }
}
