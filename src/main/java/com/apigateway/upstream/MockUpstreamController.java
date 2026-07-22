package com.apigateway.upstream;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-process mock microservices used as upstreams for the gateway demo.
 */
@RestController
@RequestMapping("/upstream")
public class MockUpstreamController {

    private final AtomicInteger flakyFailuresRemaining = new AtomicInteger(0);

    @GetMapping("/orders")
    public Map<String, Object> listOrders() {
        return Map.of(
                "service", "orders",
                "orders", List.of(
                        Map.of("id", "o-100", "item", "Keyboard", "status", "SHIPPED"),
                        Map.of("id", "o-101", "item", "Monitor", "status", "PENDING")
                ),
                "ts", Instant.now().toString()
        );
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> getOrder(@PathVariable String id) {
        return Map.of("service", "orders", "id", id, "item", "Demo Item", "status", "SHIPPED");
    }

    @PostMapping("/orders")
    public Map<String, Object> createOrder(@RequestBody Map<String, Object> body) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "orders");
        response.put("created", true);
        response.put("payload", body);
        response.put("id", "o-" + System.currentTimeMillis());
        return response;
    }

    @GetMapping("/payments")
    public Map<String, Object> listPayments() {
        return Map.of(
                "service", "payments",
                "payments", List.of(Map.of("id", "p-1", "amount", 1999, "currency", "INR")),
                "ts", Instant.now().toString()
        );
    }

    @PostMapping("/payments")
    public Map<String, Object> charge(@RequestBody Map<String, Object> body) {
        return Map.of("service", "payments", "status", "CAPTURED", "payload", body);
    }

    @GetMapping("/catalog")
    public Map<String, Object> catalog() {
        return Map.of(
                "service", "catalog",
                "products", List.of("Keyboard", "Monitor", "Mouse"),
                "public", true
        );
    }

    /**
     * Flaky endpoint for circuit-breaker demos.
     * Arm with: POST /upstream/flaky/arm?failures=6
     */
    @GetMapping("/flaky")
    public ResponseEntity<Map<String, Object>> flaky() {
        if (flakyFailuresRemaining.get() > 0) {
            flakyFailuresRemaining.decrementAndGet();
            return ResponseEntity.status(500).body(Map.of(
                    "service", "flaky",
                    "error", "Injected failure",
                    "remainingFailures", flakyFailuresRemaining.get()
            ));
        }
        return ResponseEntity.ok(Map.of("service", "flaky", "status", "OK"));
    }

    @PostMapping("/flaky/arm")
    public Map<String, Object> armFlaky(@RequestParam(defaultValue = "6") int failures) {
        flakyFailuresRemaining.set(Math.max(0, failures));
        return Map.of("armedFailures", flakyFailuresRemaining.get());
    }
}
