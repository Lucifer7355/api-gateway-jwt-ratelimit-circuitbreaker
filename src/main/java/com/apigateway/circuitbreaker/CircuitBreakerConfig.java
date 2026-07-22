package com.apigateway.circuitbreaker;

import java.util.Objects;

public final class CircuitBreakerConfig {

    private final int failureThreshold;
    private final int successThreshold;
    private final long openStateTimeoutMs;
    private final int slidingWindowSize;

    public CircuitBreakerConfig(int failureThreshold, int successThreshold, long openStateTimeoutMs, int slidingWindowSize) {
        if (failureThreshold <= 0) {
            throw new IllegalArgumentException("failureThreshold must be > 0");
        }
        if (successThreshold <= 0) {
            throw new IllegalArgumentException("successThreshold must be > 0");
        }
        if (openStateTimeoutMs <= 0) {
            throw new IllegalArgumentException("openStateTimeoutMs must be > 0");
        }
        if (slidingWindowSize <= 0) {
            throw new IllegalArgumentException("slidingWindowSize must be > 0");
        }
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.openStateTimeoutMs = openStateTimeoutMs;
        this.slidingWindowSize = slidingWindowSize;
    }

    public int failureThreshold() {
        return failureThreshold;
    }

    public int successThreshold() {
        return successThreshold;
    }

    public long openStateTimeoutMs() {
        return openStateTimeoutMs;
    }

    public int slidingWindowSize() {
        return slidingWindowSize;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CircuitBreakerConfig that)) {
            return false;
        }
        return failureThreshold == that.failureThreshold
                && successThreshold == that.successThreshold
                && openStateTimeoutMs == that.openStateTimeoutMs
                && slidingWindowSize == that.slidingWindowSize;
    }

    @Override
    public int hashCode() {
        return Objects.hash(failureThreshold, successThreshold, openStateTimeoutMs, slidingWindowSize);
    }
}
