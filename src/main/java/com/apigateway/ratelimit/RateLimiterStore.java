package com.apigateway.ratelimit;

/**
 * Persistence backend for rate-limit counters (in-memory or Redis).
 */
public interface RateLimiterStore {

    RateLimitResult tryConsumeTokenBucket(String key, RateLimitPolicy policy);

    RateLimitResult tryConsumeSlidingWindow(String key, RateLimitPolicy policy);
}
