package com.apigateway.ratelimit;

import java.util.Objects;

public final class TokenBucketRateLimiter implements RateLimiter {

    private final RateLimiterStore store;

    public TokenBucketRateLimiter(RateLimiterStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public RateLimitResult tryAcquire(String key, RateLimitPolicy policy) {
        return store.tryConsumeTokenBucket(key, policy);
    }

    @Override
    public RateLimitAlgorithm algorithm() {
        return RateLimitAlgorithm.TOKEN_BUCKET;
    }
}
