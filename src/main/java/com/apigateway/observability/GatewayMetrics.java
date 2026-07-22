package com.apigateway.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class GatewayMetrics {

    private final MeterRegistry registry;

    public GatewayMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void incrementRequests(String routeId, String method) {
        registry.counter("gateway.requests", "route", routeId, "method", method).increment();
    }

    public void incrementErrors(String routeId, String exception) {
        registry.counter("gateway.errors", "route", routeId, "exception", exception).increment();
    }

    public void incrementRateLimited(String routeId) {
        registry.counter("gateway.rate_limited", "route", routeId).increment();
    }

    public void recordLatency(String routeId, String method, int status, long startedAtNanos) {
        long elapsed = System.nanoTime() - startedAtNanos;
        Timer.builder("gateway.latency")
                .tag("route", routeId)
                .tag("method", method)
                .tag("status", String.valueOf(status))
                .register(registry)
                .record(elapsed, TimeUnit.NANOSECONDS);
    }
}
