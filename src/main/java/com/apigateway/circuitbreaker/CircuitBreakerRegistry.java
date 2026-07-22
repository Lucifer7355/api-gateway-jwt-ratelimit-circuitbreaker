package com.apigateway.circuitbreaker;

import io.micrometer.core.instrument.MeterRegistry;

import java.time.Clock;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class CircuitBreakerRegistry {

    private final CircuitBreakerConfig defaults;
    private final Clock clock;
    private final MeterRegistry meterRegistry;
    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

    public CircuitBreakerRegistry(CircuitBreakerConfig defaults, Clock clock, MeterRegistry meterRegistry) {
        this.defaults = Objects.requireNonNull(defaults, "defaults");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.meterRegistry = Objects.requireNonNull(meterRegistry, "meterRegistry");
    }

    public CircuitBreaker getOrCreate(String routeId) {
        Objects.requireNonNull(routeId, "routeId");
        return breakers.computeIfAbsent(routeId, id -> new CircuitBreaker(id, defaults, clock, meterRegistry));
    }

    public Collection<CircuitBreaker> all() {
        return breakers.values();
    }

    public void reset(String routeId) {
        CircuitBreaker breaker = breakers.get(routeId);
        if (breaker != null) {
            breaker.reset();
        }
    }
}
