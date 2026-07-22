package com.apigateway.ratelimit;

import java.util.Objects;

public final class SlidingWindowRateLimiter implements RateLimiter {

    private final RateLimiterStore store;

    public SlidingWindowRateLimiter(RateLimiterStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public RateLimitResult tryAcquire(String key, RateLimitPolicy policy) {
        return store.tryConsumeSlidingWindow(key, policy);
    }

    @Override
    public RateLimitAlgorithm algorithm() {
        return RateLimitAlgorithm.SLIDING_WINDOW;
    }
}
