package com.controller;

import com.config.RateLimitProperties;
import com.dto.CreateUrlRequest;
import com.dto.UrlAnalyticsResponse;
import com.dto.UrlResponse;
import com.service.RateLimitService;
import com.service.UrlAnalyticsService;
import com.service.UrlShortenerService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Optional;

@RestController
@RequiredArgsConstructor
public class UrlShortenerController {
    private final UrlShortenerService urlShortenerService;
    private final UrlAnalyticsService urlAnalyticsService;
    private final RateLimitService rateLimitService;
    private final RateLimitProperties rateLimits;

    @PostMapping("/shorten")
    @ResponseStatus(HttpStatus.CREATED)
    public UrlResponse shorten(@Valid @RequestBody CreateUrlRequest request, Principal principal) {
        rateLimitService.consume("shorten:" + principal.getName(), rateLimits.shorten());
        return urlShortenerService.shorten(request, principal.getName());
    }

    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        Optional<String> originalUrl = urlShortenerService.resolve(shortCode);
        if (originalUrl.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (rateLimitService.tryConsume("click:" + request.getRemoteAddr() + ":" + shortCode, rateLimits.click())) {
            urlAnalyticsService.recordClick(shortCode, request.getRemoteAddr(),
                    request.getHeader(HttpHeaders.USER_AGENT), request.getHeader(HttpHeaders.REFERER));
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, originalUrl.get())
                .build();
    }

    @GetMapping("/stats/{shortCode}")
    public UrlResponse stats(@PathVariable String shortCode, Principal principal) {
        return urlShortenerService.getStats(shortCode, principal.getName());
    }

    @GetMapping("/analytics/{shortCode}")
    public UrlAnalyticsResponse analytics(@PathVariable String shortCode, Principal principal) {
        return urlAnalyticsService.getAnalytics(shortCode, principal.getName());
    }

    @DeleteMapping("/{shortCode}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String shortCode, Principal principal) {
        urlShortenerService.delete(shortCode, principal.getName());
    }
}
