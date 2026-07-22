package com.apigateway.demo;

import com.apigateway.auth.JwtService;
import com.apigateway.circuitbreaker.CircuitBreaker;
import com.apigateway.circuitbreaker.CircuitBreakerConfig;
import com.apigateway.circuitbreaker.CircuitBreakerRegistry;
import com.apigateway.circuitbreaker.CircuitState;
import com.apigateway.exception.CircuitOpenException;
import com.apigateway.exception.UnauthorizedException;
import com.apigateway.ratelimit.InMemoryRateLimiterStore;
import com.apigateway.ratelimit.RateLimitAlgorithm;
import com.apigateway.ratelimit.RateLimitPolicy;
import com.apigateway.ratelimit.RateLimitResult;
import com.apigateway.ratelimit.SlidingWindowRateLimiter;
import com.apigateway.ratelimit.TokenBucketRateLimiter;
import com.apigateway.routing.RouteDefinition;
import com.apigateway.routing.RouteRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Interview-grade walkthrough of core gateway algorithms without Spring Boot.
 * Run: mvn -q exec:java -Dexec.mainClass=com.apigateway.demo.GatewayDemoMain
 */
public final class GatewayDemoMain {

    private GatewayDemoMain() {
    }

    public static void main(String[] args) {
        scenarioJwt();
        scenarioTokenBucket();
        scenarioSlidingWindow();
        scenarioCircuitBreaker();
        scenarioRouteMatching();
        System.out.println();
        System.out.println("[DONE] All gateway core scenarios completed.");
    }

    private static void scenarioJwt() {
        header("JWT issue + validate + reject expired/tampered tokens");
        AtomicLong epoch = new AtomicLong(Instant.parse("2026-07-22T00:00:00Z").toEpochMilli());
        Clock clock = Clock.fixed(Instant.ofEpochMilli(epoch.get()), ZoneOffset.UTC);

        var props = new com.apigateway.config.GatewayProperties();
        props.getJwt().setSecret("change-me-to-a-very-long-secret-key-at-least-256-bits-for-hs256!!");
        props.getJwt().setIssuer("api-gateway");
        props.getJwt().setAccessTokenTtlSeconds(60);

        JwtService jwt = new JwtService(props, clock);
        action("Issue token for alice with role USER");
        String token = jwt.issueToken("alice", List.of("USER"));
        result("token length=" + token.length());

        action("Validate token");
        var user = jwt.validateAndParse(token);
        result("subject=" + user.subject() + ", roles=" + user.roles());
        why("HS256 signature + issuer + expiry checked before trust");

        action("Reject blank token");
        try {
            jwt.validateAndParse(" ");
            result("UNEXPECTED success");
        } catch (UnauthorizedException ex) {
            result("401: " + ex.getMessage());
        }

        action("Reject tampered token");
        try {
            jwt.validateAndParse(token + "x");
            result("UNEXPECTED success");
        } catch (UnauthorizedException ex) {
            result("401: " + ex.getMessage());
        }
    }

    private static void scenarioTokenBucket() {
        header("Token Bucket rate limiting (capacity=3)");
        Clock clock = Clock.systemUTC();
        var store = new InMemoryRateLimiterStore(clock);
        var limiter = new TokenBucketRateLimiter(store);
        var policy = new RateLimitPolicy(3, 3, 60);

        for (int i = 1; i <= 4; i++) {
            RateLimitResult r = limiter.tryAcquire("orders:alice", policy);
            action("Request #" + i);
            result("allowed=" + r.allowed() + ", remaining=" + r.remaining());
        }
        why("4th request denied — bucket empty until refill period elapses");
    }

    private static void scenarioSlidingWindow() {
        header("Sliding Window rate limiting (capacity=2 / window)");
        Clock clock = Clock.systemUTC();
        var store = new InMemoryRateLimiterStore(clock);
        var limiter = new SlidingWindowRateLimiter(store);
        var policy = new RateLimitPolicy(2, 2, 60);

        for (int i = 1; i <= 3; i++) {
            RateLimitResult r = limiter.tryAcquire("payments:bob", policy);
            action("Request #" + i + " algorithm=" + RateLimitAlgorithm.SLIDING_WINDOW);
            result("allowed=" + r.allowed() + ", remaining=" + r.remaining());
        }
        why("Exact count of events in the last window — no burst beyond capacity");
    }

    private static void scenarioCircuitBreaker() {
        header("Circuit Breaker CLOSED → OPEN → HALF_OPEN → CLOSED");
        AtomicLong millis = new AtomicLong(1_000_000L);
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochMilli(millis.get());
            }
        };

        var config = new CircuitBreakerConfig(3, 1, 5_000, 10);
        var registry = new CircuitBreakerRegistry(config, clock, new SimpleMeterRegistry());
        CircuitBreaker cb = registry.getOrCreate("flaky");

        action("3 consecutive failures");
        cb.recordFailure();
        cb.recordFailure();
        cb.recordFailure();
        result("state=" + cb.state());
        why("failureThreshold=3 tripped breaker to OPEN");

        action("Call while OPEN");
        try {
            cb.acquirePermission();
            result("UNEXPECTED allowed");
        } catch (CircuitOpenException ex) {
            result("fail-fast: " + ex.getMessage());
        }

        action("Advance clock past open-state timeout");
        millis.addAndGet(5_001);
        result("state after timeout=" + cb.state());
        why("OPEN expires → HALF_OPEN probe window");

        action("Probe success in HALF_OPEN");
        cb.acquirePermission();
        cb.recordSuccess();
        result("state=" + cb.state());
        why("successThreshold met → CLOSED; traffic resumes");

        if (cb.state() != CircuitState.CLOSED) {
            throw new IllegalStateException("Expected CLOSED after recovery");
        }
    }

    private static void scenarioRouteMatching() {
        header("Longest-prefix route matching");
        RouteRegistry registry = new RouteRegistry();
        registry.register(new RouteDefinition("orders", "/api/orders", "http://orders", true, true, List.of("USER"), 10, 10, 60));
        registry.register(new RouteDefinition("orders-admin", "/api/orders/admin", "http://orders-admin", true, true, List.of("ADMIN"), 10, 10, 60));

        action("Match /api/orders/admin/stats");
        result("route=" + registry.requireMatch("/api/orders/admin/stats").id());
        why("Longer prefix /api/orders/admin wins over /api/orders");

        action("Match /api/orders/42");
        result("route=" + registry.requireMatch("/api/orders/42").id());
    }

    private static void header(String title) {
        System.out.println();
        System.out.println("============================================================");
        System.out.println("[SCENARIO] " + title);
        System.out.println("============================================================");
    }

    private static void action(String msg) {
        System.out.println("[ACTION]  " + msg);
    }

    private static void result(String msg) {
        System.out.println("[RESULT]  " + msg);
    }

    private static void why(String msg) {
        System.out.println("[WHY]     " + msg);
    }
}
