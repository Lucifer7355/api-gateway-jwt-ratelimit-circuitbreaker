package com.apigateway.ratelimit;

import java.util.Objects;

public final class RateLimitPolicy {

    private final long capacity;
    private final long refillTokens;
    private final long refillPeriodSeconds;

    public RateLimitPolicy(long capacity, long refillTokens, long refillPeriodSeconds) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        if (refillTokens <= 0) {
            throw new IllegalArgumentException("refillTokens must be > 0");
        }
        if (refillPeriodSeconds <= 0) {
            throw new IllegalArgumentException("refillPeriodSeconds must be > 0");
        }
        this.capacity = capacity;
        this.refillTokens = refillTokens;
        this.refillPeriodSeconds = refillPeriodSeconds;
    }

    public long capacity() {
        return capacity;
    }

    public long refillTokens() {
        return refillTokens;
    }

    public long refillPeriodSeconds() {
        return refillPeriodSeconds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RateLimitPolicy that)) {
            return false;
        }
        return capacity == that.capacity
                && refillTokens == that.refillTokens
                && refillPeriodSeconds == that.refillPeriodSeconds;
    }

    @Override
    public int hashCode() {
        return Objects.hash(capacity, refillTokens, refillPeriodSeconds);
    }
}
