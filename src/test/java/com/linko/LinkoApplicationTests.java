package com.linko;

import com.entity.ClickEvent;
import com.repository.ClickEventRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "DB_URL=jdbc:h2:mem:linko",
        "BASE_URL=http://localhost:8081/api/v1",
        "FRONTEND_URL=http://localhost:5173",
        "REDIS_URL=redis://localhost:6379",
        "JWT_ACCESS_SECRET=test-access-secret-at-least-32-bytes-long",
        "JWT_ACCESS_EXPIRATION=900000",
        "JWT_REFRESH_SECRET=test-refresh-secret-at-least-32-bytes-long",
        "JWT_REFRESH_EXPIRATION=604800000"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
@Import(InMemoryStores.class)
class LinkoApplicationTests {
    private static final String PASSWORD = "correct-horse-battery";
    private static final AtomicInteger ADDRESSES = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ClickEventRepository clickEventRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void ownerCreatesLinkAnyoneFollowsItAndOwnerSeesAnalytics() throws Exception {
        String token = accessToken(registerAndLogin());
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
        postJson("/shorten", Map.of("originalUrl", "https://example.com")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/stats/abcdef")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/analytics/abcdef")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/abcdef")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/unknown1")).andExpect(status().isNotFound());
    }

    @Test
    void usersCannotSeeOrDeleteEachOthersLinks() throws Exception {
        String owner = accessToken(registerAndLogin());
        String intruder = accessToken(registerAndLogin());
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
        String token = accessToken(registerAndLogin());
        String code = shorten(token, Map.of(
                "originalUrl", "https://example.com/soon",
                "expiresAt", Instant.now().plusSeconds(2).toString()));

        mockMvc.perform(get("/" + code)).andExpect(status().isFound());
        Thread.sleep(2500);
        mockMvc.perform(get("/" + code)).andExpect(status().isNotFound());
    }

    @Test
    void invalidAndConflictingLinksAreRejected() throws Exception {
        String token = accessToken(registerAndLogin());
        String alias = "a" + UUID.randomUUID().toString().substring(0, 8);
        shorten(token, Map.of("originalUrl", "https://example.com", "customAlias", alias));

        mockMvc.perform(json(authorized(post("/shorten"), token),
                        Map.of("originalUrl", "https://example.com", "customAlias", alias)))
                .andExpect(status().isConflict());

        String other = accessToken(registerAndLogin());
        mockMvc.perform(json(authorized(post("/shorten"), other), Map.of("originalUrl", "http://example.com")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(authorized(post("/shorten"), other), Map.of()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(authorized(post("/shorten"), other),
                        Map.of("originalUrl", "https://example.com", "customAlias", "actuator")))
                .andExpect(status().isConflict());
    }

    @Test
    void linkCreationIsRateLimitedPerUser() throws Exception {
        String token = accessToken(registerAndLogin());
        shorten(token, Map.of("originalUrl", "https://example.com/1"));
        shorten(token, Map.of("originalUrl", "https://example.com/2"));

        mockMvc.perform(json(authorized(post("/shorten"), token), Map.of("originalUrl", "https://example.com/3")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"));
    }

    @Test
    void loginAttemptsAreRateLimitedPerAddress() throws Exception {
        Map<String, String> wrong = Map.of("email", "nobody@example.com", "password", "wrong-password");
        String address = "10.9.9.9";

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(from(json(post("/auth/login"), wrong), address)).andExpect(status().isUnauthorized());
        }
        mockMvc.perform(from(json(post("/auth/login"), wrong), address)).andExpect(status().isTooManyRequests());
    }

    @Test
    void refreshTokensRotateAndReuseRevokesTheSession() throws Exception {
        String first = registerAndLogin().get("refreshToken").asString();
        String second = read(refresh(first).andExpect(status().isOk())).get("refreshToken").asString();

        refresh(first).andExpect(status().isUnauthorized());
        refresh(second).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheRefreshToken() throws Exception {
        String refreshToken = registerAndLogin().get("refreshToken").asString();

        postJson("/auth/logout", Map.of("refreshToken", refreshToken)).andExpect(status().isNoContent());

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void tokensCannotStandInForEachOther() throws Exception {
        JsonNode tokens = registerAndLogin();

        refresh(tokens.get("accessToken").asString()).andExpect(status().isUnauthorized());
        mockMvc.perform(authorized(get("/stats/abcdef"), tokens.get("refreshToken").asString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordsBeyondTheBcryptLimitAreRejected() throws Exception {
        String tooLong = "é".repeat(40);
        postJson("/auth/register", Map.of("name", "Test", "email", uniqueEmail(), "password", tooLong))
                .andExpect(status().isBadRequest());
        postJson("/auth/login", Map.of("email", uniqueEmail(), "password", tooLong))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void analyticsGroupClicksByUtcHourAndDay() throws Exception {
        String token = accessToken(registerAndLogin());
        String code = shorten(token, Map.of("originalUrl", "https://example.com/hours"));
        clickEventRepository.saveAll(List.of(
                click(code, "2026-01-01T23:30:00Z", "https://ref.example.com"),
                click(code, "2026-01-01T23:45:00Z", "https://ref.example.com"),
                click(code, "2026-01-02T09:05:00Z", null)));

        mockMvc.perform(authorized(get("/analytics/" + code), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clicksByHour", aMapWithSize(2)))
                .andExpect(jsonPath("$.clicksByHour['23:00']").value(2))
                .andExpect(jsonPath("$.clicksByHour['9:00']").value(1))
                .andExpect(jsonPath("$.clicksByDay", aMapWithSize(2)))
                .andExpect(jsonPath("$.clicksByDay['2026-01-01']").value(2))
                .andExpect(jsonPath("$.clicksByDay['2026-01-02']").value(1))
                .andExpect(jsonPath("$.clicksByReferrer", aMapWithSize(1)))
                .andExpect(jsonPath("$.clicksByReferrer['https://ref.example.com']").value(2))
                .andExpect(jsonPath("$.recentClicks[0].timestamp").value("2026-01-02T09:05:00Z"));
    }

    @Test
    void analyticsKeepOnlyTheTopTwentyReferrers() throws Exception {
        String token = accessToken(registerAndLogin());
        String code = shorten(token, Map.of("originalUrl", "https://example.com/referrers"));
        List<ClickEvent> clicks = new ArrayList<>();
        IntStream.range(0, 25).forEach(index ->
                clicks.add(click(code, "2026-01-01T00:00:00Z", "https://ref" + index + ".example.com")));
        clicks.add(click(code, "2026-01-01T00:00:00Z", "https://ref24.example.com"));
        clickEventRepository.saveAll(clicks);

        mockMvc.perform(authorized(get("/analytics/" + code), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clicksByReferrer", aMapWithSize(20)))
                .andExpect(jsonPath("$.clicksByReferrer['https://ref24.example.com']").value(2));
    }

    @Test
    void analyticsLoadOnlyTheRecentClicks() throws Exception {
        String token = accessToken(registerAndLogin());
        String code = shorten(token, Map.of("originalUrl", "https://example.com/busy"));
        clickEventRepository.saveAll(IntStream.range(0, 50)
                .mapToObj(index -> click(code, "2026-01-01T00:00:00Z", null))
                .toList());
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        mockMvc.perform(authorized(get("/analytics/" + code), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recentClicks.length()").value(10));

        assertEquals(10, statistics.getEntityStatistics(ClickEvent.class.getName()).getLoadCount());
        statistics.setStatisticsEnabled(false);
    }

    @Test
    void registrationIsRateLimitedPerAddress() throws Exception {
        String address = "10.8.8.8";

        for (int attempt = 0; attempt < 5; attempt++) {
            Map<String, String> user = Map.of("name", "Test User", "email", uniqueEmail(), "password", PASSWORD);
            mockMvc.perform(from(json(post("/auth/register"), user), address)).andExpect(status().isCreated());
        }
        Map<String, String> user = Map.of("name", "Test User", "email", uniqueEmail(), "password", PASSWORD);
        mockMvc.perform(from(json(post("/auth/register"), user), address)).andExpect(status().isTooManyRequests());
    }

    @Test
    void tokenRefreshIsRateLimitedPerAddress() throws Exception {
        Map<String, String> junk = Map.of("refreshToken", "junk");
        String address = "10.7.7.7";

        for (int attempt = 0; attempt < 10; attempt++) {
            mockMvc.perform(from(json(post("/auth/refresh"), junk), address)).andExpect(status().isUnauthorized());
        }
        mockMvc.perform(from(json(post("/auth/refresh"), junk), address)).andExpect(status().isTooManyRequests());
    }

    @Test
    void clicksBeyondTheLimitStillRedirectButAreNotCounted() throws Exception {
        String token = accessToken(registerAndLogin());
        String code = shorten(token, Map.of("originalUrl", "https://example.com/popular"));

        for (int attempt = 0; attempt < 11; attempt++) {
            mockMvc.perform(from(get("/" + code), "10.6.6.6")).andExpect(status().isFound());
        }
        mockMvc.perform(from(get("/" + code), "10.6.6.7")).andExpect(status().isFound());

        mockMvc.perform(authorized(get("/stats/" + code), token))
                .andExpect(jsonPath("$.clickCount").value(11));
        assertEquals(11, clickEventRepository.findByShortCodeOrderByTimestampDesc(code, Limit.unlimited()).size());
    }

    private JsonNode registerAndLogin() throws Exception {
        String email = uniqueEmail();
        postJson("/auth/register", Map.of("name", "Test User", "email", email, "password", PASSWORD))
                .andExpect(status().isCreated());
        return read(postJson("/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isOk()));
    }

    private String shorten(String token, Map<String, String> body) throws Exception {
        return read(mockMvc.perform(json(authorized(post("/shorten"), token), body))
                .andExpect(status().isCreated())).get("shortCode").asString();
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return postJson("/auth/refresh", Map.of("refreshToken", refreshToken));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(from(json(post(path), body), "10.0.0." + ADDRESSES.incrementAndGet()));
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Map<String, String> body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request, String address) {
        return request.with(servletRequest -> {
            servletRequest.setRemoteAddr(address);
            return servletRequest;
        });
    }

    private JsonNode read(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ClickEvent click(String shortCode, String timestamp, String referrer) {
        return ClickEvent.builder()
                .shortCode(shortCode)
                .timestamp(Instant.parse(timestamp))
                .referrer(referrer)
                .build();
    }

    private String accessToken(JsonNode tokens) {
        return tokens.get("accessToken").asString();
    }

    private String uniqueEmail() {
        return UUID.randomUUID() + "@example.com";
    }
}
