package com.apigateway.ratelimit;

/**
 * Strategy interface for rate limiting algorithms.
 */
public interface RateLimiter {

    RateLimitResult tryAcquire(String key, RateLimitPolicy policy);

    RateLimitAlgorithm algorithm();
}
