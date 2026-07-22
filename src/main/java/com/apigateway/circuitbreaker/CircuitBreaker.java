package com.apigateway.circuitbreaker;

import com.apigateway.exception.CircuitOpenException;
import io.micrometer.core.instrument.MeterRegistry;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Thread-safe circuit breaker with CLOSED → OPEN → HALF_OPEN transitions.
 * Uses a sliding window of recent call outcomes to decide when to open.
 */
public final class CircuitBreaker {

    private final String name;
    private final CircuitBreakerConfig config;
    private final Clock clock;
    private final MeterRegistry meterRegistry;
    private final ReentrantLock lock = new ReentrantLock();

    private CircuitState state = CircuitState.CLOSED;
    private long openedAtEpochMs;
    private final Deque<Boolean> window = new ArrayDeque<>();
    private final AtomicInteger halfOpenSuccesses = new AtomicInteger(0);

    public CircuitBreaker(String name, CircuitBreakerConfig config, Clock clock, MeterRegistry meterRegistry) {
        this.name = Objects.requireNonNull(name, "name");
        this.config = Objects.requireNonNull(config, "config");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.meterRegistry = Objects.requireNonNull(meterRegistry, "meterRegistry");
    }

    public String name() {
        return name;
    }

    public CircuitState state() {
        lock.lock();
        try {
            maybeTransitionFromOpen();
            return state;
        } finally {
            lock.unlock();
        }
    }

    public CircuitBreakerSnapshot snapshot() {
        lock.lock();
        try {
            maybeTransitionFromOpen();
            long failures = window.stream().filter(ok -> !ok).count();
            return new CircuitBreakerSnapshot(name, state, window.size(), failures, halfOpenSuccesses.get(), openedAtEpochMs);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Acquire permission to call the upstream. Throws if OPEN.
     */
    public void acquirePermission() {
        lock.lock();
        try {
            maybeTransitionFromOpen();
            if (state == CircuitState.OPEN) {
                meterRegistry.counter("gateway.circuit.rejected", "route", name).increment();
                throw new CircuitOpenException(name, "Circuit OPEN for route '" + name + "' — failing fast");
            }
        } finally {
            lock.unlock();
        }
    }

    public void recordSuccess() {
        lock.lock();
        try {
            meterRegistry.counter("gateway.circuit.success", "route", name).increment();
            if (state == CircuitState.HALF_OPEN) {
                int successes = halfOpenSuccesses.incrementAndGet();
                if (successes >= config.successThreshold()) {
                    transitionTo(CircuitState.CLOSED);
                    window.clear();
                    halfOpenSuccesses.set(0);
                }
                return;
            }
            pushOutcome(true);
        } finally {
            lock.unlock();
        }
    }

    public void recordFailure() {
        lock.lock();
        try {
            meterRegistry.counter("gateway.circuit.failure", "route", name).increment();
            if (state == CircuitState.HALF_OPEN) {
                transitionTo(CircuitState.OPEN);
                halfOpenSuccesses.set(0);
                openedAtEpochMs = clock.millis();
                return;
            }
            pushOutcome(false);
            long failures = window.stream().filter(ok -> !ok).count();
            if (failures >= config.failureThreshold()) {
                transitionTo(CircuitState.OPEN);
                openedAtEpochMs = clock.millis();
            }
        } finally {
            lock.unlock();
        }
    }

    public void reset() {
        lock.lock();
        try {
            transitionTo(CircuitState.CLOSED);
            window.clear();
            halfOpenSuccesses.set(0);
            openedAtEpochMs = 0;
        } finally {
            lock.unlock();
        }
    }

    private void pushOutcome(boolean success) {
        window.addLast(success);
        while (window.size() > config.slidingWindowSize()) {
            window.removeFirst();
        }
    }

    private void maybeTransitionFromOpen() {
        if (state == CircuitState.OPEN) {
            long elapsed = clock.millis() - openedAtEpochMs;
            if (elapsed >= config.openStateTimeoutMs()) {
                transitionTo(CircuitState.HALF_OPEN);
                halfOpenSuccesses.set(0);
            }
        }
    }

    private void transitionTo(CircuitState next) {
        this.state = next;
        meterRegistry.counter("gateway.circuit.state.transition", "route", name, "to", next.name()).increment();
    }

    public record CircuitBreakerSnapshot(
            String name,
            CircuitState state,
            int windowSize,
            long failuresInWindow,
            int halfOpenSuccesses,
            long openedAtEpochMs
    ) {
    }
}
