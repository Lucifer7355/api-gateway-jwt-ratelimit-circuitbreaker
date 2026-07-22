package com.apigateway;

import com.apigateway.circuitbreaker.CircuitBreakerRegistry;
import com.apigateway.circuitbreaker.CircuitState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Test
    void catalog_publicRoute_doesNotRequireAuth() {
        ResponseEntity<String> response = restTemplate.getForEntity("/api/catalog", String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getHeaders().containsKey("X-Correlation-Id"));
        assertEquals("catalog", response.getHeaders().getFirst("X-Gateway-Route"));
        assertTrue(response.getBody().contains("\"public\":true") || response.getBody().contains("\"public\": true"));
    }

    @Test
    void orders_withoutToken_returns401() {
        ResponseEntity<String> response = restTemplate.getForEntity("/api/orders", String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void login_thenOrders_proxiesUpstream() throws Exception {
        String token = login("alice", "alice-secret");
        HttpHeaders headers = bearer(token);
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/orders", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("alice", response.getHeaders().getFirst("X-User-Id"));
        assertTrue(response.getBody().contains("orders"));
    }

    @Test
    void flaky_adminOnly_forbiddenForUserRole() throws Exception {
        String token = login("alice", "alice-secret");
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/flaky", HttpMethod.GET, new HttpEntity<>(bearer(token)), String.class);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void rateLimit_whenExceeded_returns429() throws Exception {
        String token = login("carol", "carol-secret");
        int status429 = 0;
        for (int i = 0; i < 5; i++) {
            ResponseEntity<String> response = restTemplate.exchange(
                    "/api/payments", HttpMethod.GET, new HttpEntity<>(bearer(token)), String.class);
            if (response.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                status429++;
            }
        }
        assertTrue(status429 >= 1, "expected 429 after exhausting payments quota of 3");
    }

    @Test
    void circuitBreaker_opensAfterInjectedFailures() throws Exception {
        circuitBreakerRegistry.reset("flaky");
        restTemplate.postForEntity("/upstream/flaky/arm?failures=5", null, Map.class);

        String token = login("bob", "bob-secret");
        for (int i = 0; i < 5; i++) {
            restTemplate.exchange("/api/flaky", HttpMethod.GET, new HttpEntity<>(bearer(token)), String.class);
        }

        assertEquals(CircuitState.OPEN, circuitBreakerRegistry.getOrCreate("flaky").state());

        ResponseEntity<String> rejected = restTemplate.exchange(
                "/api/flaky", HttpMethod.GET, new HttpEntity<>(bearer(token)), String.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, rejected.getStatusCode());
        assertTrue(rejected.getBody().contains("OPEN"));
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/auth/login",
                Map.of("username", username, "password", password),
                String.class
        );
        assertEquals(HttpStatus.OK, response.getStatusCode());
        JsonNode node = objectMapper.readTree(response.getBody());
        return node.get("accessToken").asText();
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
