package com.apigateway.circuitbreaker;

import com.apigateway.exception.CircuitOpenException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CircuitBreakerTest {

    @Test
    void recordFailure_whenThresholdReached_opensCircuit() {
        AtomicLong millis = new AtomicLong(0);
        CircuitBreaker cb = newBreaker(millis, new CircuitBreakerConfig(2, 1, 1_000, 10));

        cb.recordFailure();
        assertEquals(CircuitState.CLOSED, cb.state());
        cb.recordFailure();
        assertEquals(CircuitState.OPEN, cb.state());
        assertThrows(CircuitOpenException.class, cb::acquirePermission);
    }

    @Test
    void openTimeout_movesToHalfOpen_thenSuccessCloses() {
        AtomicLong millis = new AtomicLong(0);
        CircuitBreaker cb = newBreaker(millis, new CircuitBreakerConfig(1, 1, 500, 10));

        cb.recordFailure();
        assertEquals(CircuitState.OPEN, cb.state());

        millis.set(500);
        assertEquals(CircuitState.HALF_OPEN, cb.state());

        cb.acquirePermission();
        cb.recordSuccess();
        assertEquals(CircuitState.CLOSED, cb.state());
    }

    @Test
    void halfOpenFailure_reopens() {
        AtomicLong millis = new AtomicLong(0);
        CircuitBreaker cb = newBreaker(millis, new CircuitBreakerConfig(1, 2, 100, 10));

        cb.recordFailure();
        millis.set(100);
        assertEquals(CircuitState.HALF_OPEN, cb.state());
        cb.recordFailure();
        assertEquals(CircuitState.OPEN, cb.state());
    }

    private static CircuitBreaker newBreaker(AtomicLong millis, CircuitBreakerConfig config) {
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
        return new CircuitBreaker("test", config, clock, new SimpleMeterRegistry());
    }
}
