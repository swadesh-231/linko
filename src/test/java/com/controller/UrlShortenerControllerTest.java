package com.controller;

import com.integration.IntegrationTest;
import com.dto.LoginRequest;
import com.dto.UserRequest;
import com.repository.ClickEventRepository;
import com.security.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpHeaders;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UrlShortenerControllerTest extends IntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private ClickEventRepository clickEventRepository;

    @Test
    void ownerCreatesLinkAnyoneFollowsItAndOwnerSeesAnalytics() throws Exception {
        String token = accessToken();
        String code = shorten(token, Map.of("originalUrl", "https://example.com/a"));

        mockMvc.perform(get("/" + code).header(HttpHeaders.REFERER, "https://ref.example.com"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, "https://example.com/a"));

        mockMvc.perform(authorized(get("/stats/" + code), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount").value(1))
                .andExpect(jsonPath("$.shortUrl").value("http://localhost:8081/api/v1/" + code));

        mockMvc.perform(authorized(get("/analytics/" + code), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(1))
                .andExpect(jsonPath("$.recentClicks[0].referrer").value("https://ref.example.com"))
                .andExpect(jsonPath("$.clicksByReferrer['https://ref.example.com']").value(1));
    }

    @Test
    void anonymousCallersReachOnlyAuthAndRedirects() throws Exception {
        mockMvc.perform(json(post("/shorten"), Map.of("originalUrl", "https://example.com")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/stats/abcdef")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/analytics/abcdef")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/abcdef")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/unknown1")).andExpect(status().isNotFound());
    }

    @Test
    void usersCannotSeeOrDeleteEachOthersLinks() throws Exception {
        String owner = accessToken();
        String intruder = accessToken();
        String code = shorten(owner, Map.of("originalUrl", "https://example.com/private"));

        mockMvc.perform(authorized(get("/stats/" + code), intruder)).andExpect(status().isNotFound());
        mockMvc.perform(authorized(get("/analytics/" + code), intruder)).andExpect(status().isNotFound());
        mockMvc.perform(authorized(delete("/" + code), intruder)).andExpect(status().isNotFound());

        mockMvc.perform(get("/" + code)).andExpect(status().isFound());
        mockMvc.perform(authorized(delete("/" + code), owner)).andExpect(status().isNoContent());
        mockMvc.perform(get("/" + code)).andExpect(status().isNotFound());
    }

    @Test
    void expiredLinksStopRedirectingEvenWhenCached() throws Exception {
        String code = shorten(accessToken(), Map.of(
                "originalUrl", "https://example.com/soon",
                "expiresAt", Instant.now().plusSeconds(2).toString()));

        mockMvc.perform(get("/" + code)).andExpect(status().isFound());
        Thread.sleep(2500);
        mockMvc.perform(get("/" + code)).andExpect(status().isNotFound());
    }

    @Test
    void invalidAndConflictingLinksAreRejected() throws Exception {
        String token = accessToken();
        String alias = "a" + UUID.randomUUID().toString().substring(0, 8);
        shorten(token, Map.of("originalUrl", "https://example.com", "customAlias", alias));

        mockMvc.perform(json(authorized(post("/shorten"), token),
                        Map.of("originalUrl", "https://example.com", "customAlias", alias)))
                .andExpect(status().isConflict());

        String other = accessToken();
        mockMvc.perform(json(authorized(post("/shorten"), other), Map.of("originalUrl", "http://example.com")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(authorized(post("/shorten"), other), Map.of()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(authorized(post("/shorten"), other),
                        Map.of("originalUrl", "https://example.com", "customAlias", "actuator")))
                .andExpect(status().isConflict());
        mockMvc.perform(json(authorized(post("/shorten"), other),
                        Map.of("originalUrl", "https://example.com", "customAlias", "health")))
                .andExpect(status().isConflict());
    }

    @Test
    void linkCreationIsRateLimitedPerUser() throws Exception {
        String token = accessToken();
        shorten(token, Map.of("originalUrl", "https://example.com/1"));
        shorten(token, Map.of("originalUrl", "https://example.com/2"));

        mockMvc.perform(json(authorized(post("/shorten"), token), Map.of("originalUrl", "https://example.com/3")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER,
                        matchesPattern("[1-9]|[1-5][0-9]|60")));
    }

    @Test
    void clicksBeyondTheLimitStillRedirectButAreNotCounted() throws Exception {
        String token = accessToken();
        String code = shorten(token, Map.of("originalUrl", "https://example.com/popular"));

        for (int attempt = 0; attempt < 11; attempt++) {
            mockMvc.perform(from(get("/" + code), "10.6.6.6")).andExpect(status().isFound());
        }
        mockMvc.perform(from(get("/" + code), "10.6.6.7")).andExpect(status().isFound());

        mockMvc.perform(authorized(get("/stats/" + code), token))
                .andExpect(jsonPath("$.clickCount").value(11));
        assertEquals(11, clickEventRepository.findByShortCodeOrderByTimestampDesc(code, Limit.unlimited()).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https:foo",
            "https:///path",
            "https://bank.example@evil.example",
            "https://evil.example\\@bank.example",
            "https://localhost:8081/api/v1/loop",
            "https://LOCALHOST:9/loop",
            "https://localhost./loop",
            "https://%6Cocalhost/loop",
            "https://example.com/a b",
            "https://example.com/a\r\nSet-Cookie:x"
    })
    void linksThatCouldMisleadAreRejected(String url) throws Exception {
        mockMvc.perform(json(authorized(post("/shorten"), accessToken()), Map.of("originalUrl", url)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com:8443/p?x=1|2",
            "https://my_site.example.com/",
            "https://münchen.example/ü"
    })
    void unusualButValidLinksAreAccepted(String url) throws Exception {
        mockMvc.perform(json(authorized(post("/shorten"), accessToken()), Map.of("originalUrl", url)))
                .andExpect(status().isCreated());
    }

    private String accessToken() {
        String email = uniqueEmail();
        authService.registerUser(new UserRequest("Test User", email, PASSWORD));
        return authService.login(new LoginRequest(email, PASSWORD)).accessToken();
    }

    private String shorten(String token, Map<String, String> body) throws Exception {
        return read(mockMvc.perform(json(authorized(post("/shorten"), token), body))
                .andExpect(status().isCreated())).get("shortCode").asString();
    }
}
