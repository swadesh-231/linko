package com.config;

import com.service.UrlShortenerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class CleanupScheduler {
    private final UrlShortenerService urlShortenerService;

    @Scheduled(fixedRateString = "${app.cleanup.interval-minutes}", timeUnit = TimeUnit.MINUTES)
    public void cleanupExpiredUrls() {
        int cleaned = urlShortenerService.deactivateExpired();
        if (cleaned > 0) {
            log.info("Cleaned up {} expired URLs", cleaned);
        }
    }
}
