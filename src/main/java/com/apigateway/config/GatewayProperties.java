package com.apigateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "gateway")
public class GatewayProperties {

    private final Jwt jwt = new Jwt();
    private final RateLimit rateLimit = new RateLimit();
    private final CircuitBreaker circuitBreaker = new CircuitBreaker();
    private final Proxy proxy = new Proxy();
    private List<RouteConfig> routes = new ArrayList<>();

    public Jwt getJwt() {
        return jwt;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }

    public Proxy getProxy() {
        return proxy;
    }

    public List<RouteConfig> getRoutes() {
        return routes;
    }

    public void setRoutes(List<RouteConfig> routes) {
        this.routes = routes;
    }

    public static class Jwt {
        private String secret;
        private String issuer = "api-gateway";
        private long accessTokenTtlSeconds = 3600;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public long getAccessTokenTtlSeconds() {
            return accessTokenTtlSeconds;
        }

        public void setAccessTokenTtlSeconds(long accessTokenTtlSeconds) {
            this.accessTokenTtlSeconds = accessTokenTtlSeconds;
        }
    }

    public static class RateLimit {
        private String strategy = "TOKEN_BUCKET";
        private long defaultCapacity = 20;
        private long defaultRefillTokens = 20;
        private long defaultRefillPeriodSeconds = 60;
        private boolean useRedis = true;

        public String getStrategy() {
            return strategy;
        }

        public void setStrategy(String strategy) {
            this.strategy = strategy;
        }

        public long getDefaultCapacity() {
            return defaultCapacity;
        }

        public void setDefaultCapacity(long defaultCapacity) {
            this.defaultCapacity = defaultCapacity;
        }

        public long getDefaultRefillTokens() {
            return defaultRefillTokens;
        }

        public void setDefaultRefillTokens(long defaultRefillTokens) {
            this.defaultRefillTokens = defaultRefillTokens;
        }

        public long getDefaultRefillPeriodSeconds() {
            return defaultRefillPeriodSeconds;
        }

        public void setDefaultRefillPeriodSeconds(long defaultRefillPeriodSeconds) {
            this.defaultRefillPeriodSeconds = defaultRefillPeriodSeconds;
        }

        public boolean isUseRedis() {
            return useRedis;
        }

        public void setUseRedis(boolean useRedis) {
            this.useRedis = useRedis;
        }
    }

    public static class CircuitBreaker {
        private int failureThreshold = 5;
        private int successThreshold = 2;
        private long openStateTimeoutMs = 10_000;
        private int slidingWindowSize = 20;

        public int getFailureThreshold() {
            return failureThreshold;
        }

        public void setFailureThreshold(int failureThreshold) {
            this.failureThreshold = failureThreshold;
        }

        public int getSuccessThreshold() {
            return successThreshold;
        }

        public void setSuccessThreshold(int successThreshold) {
            this.successThreshold = successThreshold;
        }

        public long getOpenStateTimeoutMs() {
            return openStateTimeoutMs;
        }

        public void setOpenStateTimeoutMs(long openStateTimeoutMs) {
            this.openStateTimeoutMs = openStateTimeoutMs;
        }

        public int getSlidingWindowSize() {
            return slidingWindowSize;
        }

        public void setSlidingWindowSize(int slidingWindowSize) {
            this.slidingWindowSize = slidingWindowSize;
        }
    }

    public static class Proxy {
        private int connectTimeoutMs = 2000;
        private int readTimeoutMs = 5000;

        public int getConnectTimeoutMs() {
            return connectTimeoutMs;
        }

        public void setConnectTimeoutMs(int connectTimeoutMs) {
            this.connectTimeoutMs = connectTimeoutMs;
        }

        public int getReadTimeoutMs() {
            return readTimeoutMs;
        }

        public void setReadTimeoutMs(int readTimeoutMs) {
            this.readTimeoutMs = readTimeoutMs;
        }
    }

    public static class RouteConfig {
        private String id;
        private String pathPrefix;
        private String upstream;
        private boolean stripPrefix = true;
        private boolean authRequired = true;
        private List<String> requiredRoles = new ArrayList<>();
        private long rateLimitCapacity = 20;
        private long rateLimitRefillTokens = 20;
        private long rateLimitRefillPeriodSeconds = 60;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getPathPrefix() {
            return pathPrefix;
        }

        public void setPathPrefix(String pathPrefix) {
            this.pathPrefix = pathPrefix;
        }

        public String getUpstream() {
            return upstream;
        }

        public void setUpstream(String upstream) {
            this.upstream = upstream;
        }

        public boolean isStripPrefix() {
            return stripPrefix;
        }

        public void setStripPrefix(boolean stripPrefix) {
            this.stripPrefix = stripPrefix;
        }

        public boolean isAuthRequired() {
            return authRequired;
        }

        public void setAuthRequired(boolean authRequired) {
            this.authRequired = authRequired;
        }

        public List<String> getRequiredRoles() {
            return requiredRoles;
        }

        public void setRequiredRoles(List<String> requiredRoles) {
            this.requiredRoles = requiredRoles;
        }

        public long getRateLimitCapacity() {
            return rateLimitCapacity;
        }

        public void setRateLimitCapacity(long rateLimitCapacity) {
            this.rateLimitCapacity = rateLimitCapacity;
        }

        public long getRateLimitRefillTokens() {
            return rateLimitRefillTokens;
        }

        public void setRateLimitRefillTokens(long rateLimitRefillTokens) {
            this.rateLimitRefillTokens = rateLimitRefillTokens;
        }

        public long getRateLimitRefillPeriodSeconds() {
            return rateLimitRefillPeriodSeconds;
        }

        public void setRateLimitRefillPeriodSeconds(long rateLimitRefillPeriodSeconds) {
            this.rateLimitRefillPeriodSeconds = rateLimitRefillPeriodSeconds;
        }
    }
}
