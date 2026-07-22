package com.apigateway.ratelimit;

public record RateLimitResult(
        boolean allowed,
        long remaining,
        long limit,
        long resetEpochSeconds
) {
    public static RateLimitResult allow(long remaining, long limit, long resetEpochSeconds) {
        return new RateLimitResult(true, remaining, limit, resetEpochSeconds);
    }

    public static RateLimitResult deny(long limit, long resetEpochSeconds) {
        return new RateLimitResult(false, 0, limit, resetEpochSeconds);
    }
}
