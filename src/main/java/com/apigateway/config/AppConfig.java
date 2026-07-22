package com.apigateway.config;

import com.apigateway.circuitbreaker.CircuitBreakerConfig;
import com.apigateway.circuitbreaker.CircuitBreakerRegistry;
import com.apigateway.ratelimit.InMemoryRateLimiterStore;
import com.apigateway.ratelimit.RateLimiterFactory;
import com.apigateway.ratelimit.RateLimiterStore;
import com.apigateway.ratelimit.RedisRateLimiterStore;
import com.apigateway.routing.RouteDefinition;
import com.apigateway.routing.RouteRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.util.List;

@Configuration
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    RouteRegistry routeRegistry(GatewayProperties properties) {
        RouteRegistry registry = new RouteRegistry();
        List<GatewayProperties.RouteConfig> routes = properties.getRoutes();
        if (routes != null) {
            for (GatewayProperties.RouteConfig cfg : routes) {
                registry.register(toDefinition(cfg));
            }
        }
        return registry;
    }

    @Bean
    CircuitBreakerRegistry circuitBreakerRegistry(GatewayProperties properties, Clock clock, MeterRegistry meterRegistry) {
        CircuitBreakerConfig defaults = new CircuitBreakerConfig(
                properties.getCircuitBreaker().getFailureThreshold(),
                properties.getCircuitBreaker().getSuccessThreshold(),
                properties.getCircuitBreaker().getOpenStateTimeoutMs(),
                properties.getCircuitBreaker().getSlidingWindowSize()
        );
        return new CircuitBreakerRegistry(defaults, clock, meterRegistry);
    }

    @Bean
    @ConditionalOnProperty(prefix = "gateway.rate-limit", name = "use-redis", havingValue = "true")
    RateLimiterStore redisRateLimiterStore(StringRedisTemplate redisTemplate, Clock clock) {
        return new RedisRateLimiterStore(redisTemplate, clock);
    }

    @Bean
    @ConditionalOnProperty(prefix = "gateway.rate-limit", name = "use-redis", havingValue = "false", matchIfMissing = true)
    RateLimiterStore inMemoryRateLimiterStore(Clock clock) {
        return new InMemoryRateLimiterStore(clock);
    }

    @Bean
    RateLimiterFactory rateLimiterFactory(GatewayProperties properties, RateLimiterStore store, Clock clock) {
        return new RateLimiterFactory(properties.getRateLimit(), store, clock);
    }

    @Bean
    @ConditionalOnProperty(prefix = "gateway.rate-limit", name = "use-redis", havingValue = "true")
    StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }

    @Bean
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    private static RouteDefinition toDefinition(GatewayProperties.RouteConfig cfg) {
        return new RouteDefinition(
                cfg.getId(),
                cfg.getPathPrefix(),
                cfg.getUpstream(),
                cfg.isStripPrefix(),
                cfg.isAuthRequired(),
                cfg.getRequiredRoles() == null ? List.of() : List.copyOf(cfg.getRequiredRoles()),
                cfg.getRateLimitCapacity(),
                cfg.getRateLimitRefillTokens(),
                cfg.getRateLimitRefillPeriodSeconds()
        );
    }
}
