package com.apigateway.filter;

import com.apigateway.exception.RateLimitExceededException;
import com.apigateway.observability.GatewayMetrics;
import com.apigateway.ratelimit.RateLimitPolicy;
import com.apigateway.ratelimit.RateLimitResult;
import com.apigateway.ratelimit.RateLimiter;
import com.apigateway.ratelimit.RateLimiterFactory;
import com.apigateway.routing.RouteDefinition;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(40)
public class RateLimitFilter implements GatewayFilter {

    private final RateLimiterFactory rateLimiterFactory;
    private final GatewayMetrics metrics;

    public RateLimitFilter(RateLimiterFactory rateLimiterFactory, GatewayMetrics metrics) {
        this.rateLimiterFactory = rateLimiterFactory;
        this.metrics = metrics;
    }

    @Override
    public void filter(GatewayContext context, GatewayFilterChain chain) throws Exception {
        RouteDefinition route = context.route();
        RateLimitPolicy policy = new RateLimitPolicy(
                route.rateLimitCapacity(),
                route.rateLimitRefillTokens(),
                route.rateLimitRefillPeriodSeconds()
        );
        String principal = context.user().map(u -> u.subject()).orElse(clientIp(context));
        String key = route.id() + ":" + principal;

        RateLimiter limiter = rateLimiterFactory.defaultLimiter();
        RateLimitResult result = limiter.tryAcquire(key, policy);
        context.setRateLimitResult(result);

        context.response().setHeader("X-RateLimit-Limit", String.valueOf(result.limit()));
        context.response().setHeader("X-RateLimit-Remaining", String.valueOf(result.remaining()));
        context.response().setHeader("X-RateLimit-Reset", String.valueOf(result.resetEpochSeconds()));
        context.response().setHeader("X-RateLimit-Algorithm", limiter.algorithm().name());

        if (!result.allowed()) {
            metrics.incrementRateLimited(route.id());
            throw new RateLimitExceededException(result.limit(), result.resetEpochSeconds());
        }
        chain.doFilter(context);
    }

    private static String clientIp(GatewayContext context) {
        String forwarded = context.request().getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return context.request().getRemoteAddr() == null ? "unknown" : context.request().getRemoteAddr();
    }
}
