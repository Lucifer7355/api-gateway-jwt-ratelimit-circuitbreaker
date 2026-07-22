package com.apigateway.ratelimit;

import com.apigateway.config.GatewayProperties;

import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Registry-style factory — avoids switch explosion when adding algorithms.
 */
public final class RateLimiterFactory {

    private final Map<RateLimitAlgorithm, RateLimiter> limiters = new EnumMap<>(RateLimitAlgorithm.class);
    private final RateLimitAlgorithm defaultAlgorithm;
    private final RateLimitPolicy defaultPolicy;

    public RateLimiterFactory(GatewayProperties.RateLimit props, RateLimiterStore store, Clock clock) {
        Objects.requireNonNull(props, "props");
        Objects.requireNonNull(store, "store");
        Objects.requireNonNull(clock, "clock");
        limiters.put(RateLimitAlgorithm.TOKEN_BUCKET, new TokenBucketRateLimiter(store));
        limiters.put(RateLimitAlgorithm.SLIDING_WINDOW, new SlidingWindowRateLimiter(store));
        this.defaultAlgorithm = RateLimitAlgorithm.valueOf(props.getStrategy().trim().toUpperCase());
        this.defaultPolicy = new RateLimitPolicy(
                props.getDefaultCapacity(),
                props.getDefaultRefillTokens(),
                props.getDefaultRefillPeriodSeconds()
        );
    }

    public RateLimiter get(RateLimitAlgorithm algorithm) {
        RateLimiter limiter = limiters.get(algorithm);
        if (limiter == null) {
            throw new IllegalArgumentException("Unsupported rate limit algorithm: " + algorithm);
        }
        return limiter;
    }

    public RateLimiter defaultLimiter() {
        return get(defaultAlgorithm);
    }

    public RateLimitPolicy defaultPolicy() {
        return defaultPolicy;
    }

    public RateLimitAlgorithm defaultAlgorithm() {
        return defaultAlgorithm;
    }
}
