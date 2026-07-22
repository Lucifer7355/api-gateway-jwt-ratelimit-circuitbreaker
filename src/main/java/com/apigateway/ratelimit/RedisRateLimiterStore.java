package com.apigateway.ratelimit;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Redis-backed distributed rate limiting for multi-instance gateways.
 * Token bucket uses an atomic Lua script; sliding window uses a sorted set of timestamps.
 */
public final class RedisRateLimiterStore implements RateLimiterStore {

    private static final DefaultRedisScript<List> TOKEN_BUCKET_SCRIPT = new DefaultRedisScript<>();
    private static final DefaultRedisScript<List> SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>();

    static {
        TOKEN_BUCKET_SCRIPT.setResultType(List.class);
        TOKEN_BUCKET_SCRIPT.setScriptText("""
                local key = KEYS[1]
                local capacity = tonumber(ARGV[1])
                local refill_tokens = tonumber(ARGV[2])
                local period_ms = tonumber(ARGV[3])
                local now = tonumber(ARGV[4])
                local requested = 1

                local data = redis.call('HMGET', key, 'tokens', 'ts')
                local tokens = tonumber(data[1])
                local ts = tonumber(data[2])

                if tokens == nil then
                  tokens = capacity
                  ts = now
                end

                local elapsed = now - ts
                if elapsed > 0 then
                  local periods = math.floor(elapsed / period_ms)
                  if periods > 0 then
                    tokens = math.min(capacity, tokens + periods * refill_tokens)
                    ts = ts + periods * period_ms
                  end
                end

                local allowed = 0
                if tokens >= requested then
                  tokens = tokens - requested
                  allowed = 1
                end

                redis.call('HMSET', key, 'tokens', tokens, 'ts', ts)
                redis.call('PEXPIRE', key, period_ms * 2)

                local reset_at = math.floor(ts / 1000) + math.floor(period_ms / 1000)
                return {allowed, tokens, capacity, reset_at}
                """);

        SLIDING_WINDOW_SCRIPT.setResultType(List.class);
        SLIDING_WINDOW_SCRIPT.setScriptText("""
                local key = KEYS[1]
                local capacity = tonumber(ARGV[1])
                local window_ms = tonumber(ARGV[2])
                local now = tonumber(ARGV[3])
                local member = ARGV[4]

                redis.call('ZREMRANGEBYSCORE', key, 0, now - window_ms)
                local count = redis.call('ZCARD', key)
                local allowed = 0
                if count < capacity then
                  redis.call('ZADD', key, now, member)
                  allowed = 1
                  count = count + 1
                end
                redis.call('PEXPIRE', key, window_ms)
                local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                local reset_at
                if oldest[2] then
                  reset_at = math.floor((tonumber(oldest[2]) + window_ms) / 1000)
                else
                  reset_at = math.floor(now / 1000) + math.floor(window_ms / 1000)
                end
                local remaining = capacity - count
                if remaining < 0 then remaining = 0 end
                return {allowed, remaining, capacity, reset_at}
                """);
    }

    private final StringRedisTemplate redis;
    private final Clock clock;

    public RedisRateLimiterStore(StringRedisTemplate redis, Clock clock) {
        this.redis = Objects.requireNonNull(redis, "redis");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    @SuppressWarnings("unchecked")
    public RateLimitResult tryConsumeTokenBucket(String key, RateLimitPolicy policy) {
        long now = clock.millis();
        List<?> result = redis.execute(
                TOKEN_BUCKET_SCRIPT,
                List.of("gw:rl:tb:" + key),
                String.valueOf(policy.capacity()),
                String.valueOf(policy.refillTokens()),
                String.valueOf(policy.refillPeriodSeconds() * 1000L),
                String.valueOf(now)
        );
        return toResult(result);
    }

    @Override
    @SuppressWarnings("unchecked")
    public RateLimitResult tryConsumeSlidingWindow(String key, RateLimitPolicy policy) {
        long now = clock.millis();
        String member = now + ":" + Thread.currentThread().threadId() + ":" + Math.random();
        List<?> result = redis.execute(
                SLIDING_WINDOW_SCRIPT,
                List.of("gw:rl:sw:" + key),
                String.valueOf(policy.capacity()),
                String.valueOf(policy.refillPeriodSeconds() * 1000L),
                String.valueOf(now),
                member
        );
        return toResult(result);
    }

    private static RateLimitResult toResult(List<?> result) {
        if (result == null || result.size() < 4) {
            throw new IllegalStateException("Unexpected Redis rate-limit script response");
        }
        long allowedFlag = ((Number) result.get(0)).longValue();
        long remaining = ((Number) result.get(1)).longValue();
        long limit = ((Number) result.get(2)).longValue();
        long reset = ((Number) result.get(3)).longValue();
        return allowedFlag == 1L
                ? RateLimitResult.allow(remaining, limit, reset)
                : RateLimitResult.deny(limit, reset);
    }
}
