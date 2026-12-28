package com.controller;

import com.integration.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest extends IntegrationTest {

    @Test
    void registerReturnsTheUserWithoutThePassword() throws Exception {
        String email = uniqueEmail();

        postJson("/auth/register", Map.of("name", "Test User", "email", email, "password", PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist());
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
    void loginAttemptsAreRateLimitedPerAddress() throws Exception {
        Map<String, String> wrong = Map.of("email", "nobody@example.com", "password", "wrong-password");

        for (int attempt = 0; attempt < 5; attempt++) {
            postJson("/auth/login", wrong).andExpect(status().isUnauthorized());
        }
        postJson("/auth/login", wrong).andExpect(status().isTooManyRequests());
    }

    @Test
    void registrationIsRateLimitedPerAddress() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            register().andExpect(status().isCreated());
        }
        register().andExpect(status().isTooManyRequests());
    }

    @Test
    void tokenRefreshIsRateLimitedPerAddress() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) {
            refresh("junk").andExpect(status().isUnauthorized());
        }
        refresh("junk").andExpect(status().isTooManyRequests());
    }

    private JsonNode registerAndLogin() throws Exception {
        String email = uniqueEmail();
        postJson("/auth/register", Map.of("name", "Test User", "email", email, "password", PASSWORD))
                .andExpect(status().isCreated());
        return read(postJson("/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isOk()));
    }

    private ResultActions register() throws Exception {
        return postJson("/auth/register", Map.of("name", "Test User", "email", uniqueEmail(), "password", PASSWORD));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return postJson("/auth/refresh", Map.of("refreshToken", refreshToken));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(json(post(path), body));
    }
}
