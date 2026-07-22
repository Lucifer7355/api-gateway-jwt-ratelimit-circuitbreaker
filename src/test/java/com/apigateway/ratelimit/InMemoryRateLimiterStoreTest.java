package com.apigateway.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRateLimiterStoreTest {

    @Test
    void tryConsumeTokenBucket_whenCapacityExhausted_denies() {
        AtomicLong millis = new AtomicLong(0);
        Clock clock = mutableClock(millis);
        InMemoryRateLimiterStore store = new InMemoryRateLimiterStore(clock);
        RateLimitPolicy policy = new RateLimitPolicy(2, 2, 10);

        assertTrue(store.tryConsumeTokenBucket("k", policy).allowed());
        assertTrue(store.tryConsumeTokenBucket("k", policy).allowed());
        assertFalse(store.tryConsumeTokenBucket("k", policy).allowed());
    }

    @Test
    void tryConsumeTokenBucket_afterRefillPeriod_allowsAgain() {
        AtomicLong millis = new AtomicLong(0);
        Clock clock = mutableClock(millis);
        InMemoryRateLimiterStore store = new InMemoryRateLimiterStore(clock);
        RateLimitPolicy policy = new RateLimitPolicy(1, 1, 5);

        assertTrue(store.tryConsumeTokenBucket("k", policy).allowed());
        assertFalse(store.tryConsumeTokenBucket("k", policy).allowed());

        millis.addAndGet(5_000);
        RateLimitResult after = store.tryConsumeTokenBucket("k", policy);
        assertTrue(after.allowed());
        assertEquals(0, after.remaining());
    }

    @Test
    void tryConsumeSlidingWindow_countsEventsInWindow() {
        AtomicLong millis = new AtomicLong(1_000);
        Clock clock = mutableClock(millis);
        InMemoryRateLimiterStore store = new InMemoryRateLimiterStore(clock);
        RateLimitPolicy policy = new RateLimitPolicy(2, 2, 10);

        assertTrue(store.tryConsumeSlidingWindow("k", policy).allowed());
        millis.addAndGet(100);
        assertTrue(store.tryConsumeSlidingWindow("k", policy).allowed());
        millis.addAndGet(100);
        assertFalse(store.tryConsumeSlidingWindow("k", policy).allowed());

        millis.addAndGet(10_000);
        assertTrue(store.tryConsumeSlidingWindow("k", policy).allowed());
    }

    private static Clock mutableClock(AtomicLong millis) {
        return new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochMilli(millis.get());
            }
        };
    }
}
