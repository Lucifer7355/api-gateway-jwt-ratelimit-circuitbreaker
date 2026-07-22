package com.apigateway.ratelimit;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Process-local rate limit store. Safe for single-node demos and unit tests.
 */
public final class InMemoryRateLimiterStore implements RateLimiterStore {

    private final Clock clock;
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public InMemoryRateLimiterStore(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public RateLimitResult tryConsumeTokenBucket(String key, RateLimitPolicy policy) {
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(policy.capacity(), clock.millis()));
        bucket.lock.lock();
        try {
            refill(bucket, policy);
            long resetAt = (bucket.lastRefillEpochMs / 1000L) + policy.refillPeriodSeconds();
            if (bucket.tokens >= 1) {
                bucket.tokens -= 1;
                return RateLimitResult.allow(bucket.tokens, policy.capacity(), resetAt);
            }
            return RateLimitResult.deny(policy.capacity(), resetAt);
        } finally {
            bucket.lock.unlock();
        }
    }

    @Override
    public RateLimitResult tryConsumeSlidingWindow(String key, RateLimitPolicy policy) {
        Window window = windows.computeIfAbsent(key, k -> new Window());
        window.lock.lock();
        try {
            long now = clock.millis();
            long windowMs = policy.refillPeriodSeconds() * 1000L;
            while (!window.timestamps.isEmpty() && now - window.timestamps.peekFirst() >= windowMs) {
                window.timestamps.removeFirst();
            }
            long resetAt = window.timestamps.isEmpty()
                    ? (now / 1000L) + policy.refillPeriodSeconds()
                    : (window.timestamps.peekFirst() + windowMs) / 1000L;
            if (window.timestamps.size() < policy.capacity()) {
                window.timestamps.addLast(now);
                long remaining = policy.capacity() - window.timestamps.size();
                return RateLimitResult.allow(remaining, policy.capacity(), resetAt);
            }
            return RateLimitResult.deny(policy.capacity(), resetAt);
        } finally {
            window.lock.unlock();
        }
    }

    private void refill(Bucket bucket, RateLimitPolicy policy) {
        long now = clock.millis();
        long elapsed = now - bucket.lastRefillEpochMs;
        long periodMs = policy.refillPeriodSeconds() * 1000L;
        if (elapsed <= 0) {
            return;
        }
        long periods = elapsed / periodMs;
        if (periods > 0) {
            long add = periods * policy.refillTokens();
            bucket.tokens = Math.min(policy.capacity(), bucket.tokens + add);
            bucket.lastRefillEpochMs += periods * periodMs;
        }
    }

    private static final class Bucket {
        private final ReentrantLock lock = new ReentrantLock();
        private long tokens;
        private long lastRefillEpochMs;

        private Bucket(long tokens, long lastRefillEpochMs) {
            this.tokens = tokens;
            this.lastRefillEpochMs = lastRefillEpochMs;
        }
    }

    private static final class Window {
        private final ReentrantLock lock = new ReentrantLock();
        private final Deque<Long> timestamps = new ArrayDeque<>();
    }
}
