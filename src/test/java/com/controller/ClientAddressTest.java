package com.controller;

import com.integration.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClientAddressTest extends IntegrationTest {
    private static final String WRONG_LOGIN = "{\"email\":\"nobody@example.com\",\"password\":\"wrong-password\"}";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void eachVisitorBehindTheProxyHasTheirOwnLoginLimit() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            assertEquals(401, login("203.0.113.1", "203.0.113.1"));
        }

        assertEquals(429, login("203.0.113.1", "203.0.113.1"));
        assertEquals(401, login("203.0.113.2", "203.0.113.2"));
    }

    @Test
    void aForgedForwardedForHeaderDoesNotResetTheLoginLimit() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            assertEquals(401, login("203.0.113.1", "198.51.100." + attempt));
        }

        assertEquals(429, login("203.0.113.1", "198.51.100.200"));
    }

    private int login(String visitorAddress, String forwardedFor) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .header("CF-Connecting-IP", visitorAddress)
                .header("X-Forwarded-For", forwardedFor)
                .POST(HttpRequest.BodyPublishers.ofString(WRONG_LOGIN))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
