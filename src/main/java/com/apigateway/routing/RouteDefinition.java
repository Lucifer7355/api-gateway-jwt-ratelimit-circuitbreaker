package com.apigateway.routing;

import java.util.List;
import java.util.Objects;

public final class RouteDefinition {

    private final String id;
    private final String pathPrefix;
    private final String upstream;
    private final boolean stripPrefix;
    private final boolean authRequired;
    private final List<String> requiredRoles;
    private final long rateLimitCapacity;
    private final long rateLimitRefillTokens;
    private final long rateLimitRefillPeriodSeconds;

    public RouteDefinition(
            String id,
            String pathPrefix,
            String upstream,
            boolean stripPrefix,
            boolean authRequired,
            List<String> requiredRoles,
            long rateLimitCapacity,
            long rateLimitRefillTokens,
            long rateLimitRefillPeriodSeconds
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.pathPrefix = normalizePrefix(Objects.requireNonNull(pathPrefix, "pathPrefix"));
        this.upstream = trimTrailingSlash(Objects.requireNonNull(upstream, "upstream"));
        this.stripPrefix = stripPrefix;
        this.authRequired = authRequired;
        this.requiredRoles = List.copyOf(Objects.requireNonNull(requiredRoles, "requiredRoles"));
        this.rateLimitCapacity = rateLimitCapacity;
        this.rateLimitRefillTokens = rateLimitRefillTokens;
        this.rateLimitRefillPeriodSeconds = rateLimitRefillPeriodSeconds;
    }

    public String id() {
        return id;
    }

    public String pathPrefix() {
        return pathPrefix;
    }

    public String upstream() {
        return upstream;
    }

    public boolean stripPrefix() {
        return stripPrefix;
    }

    public boolean authRequired() {
        return authRequired;
    }

    public List<String> requiredRoles() {
        return requiredRoles;
    }

    public long rateLimitCapacity() {
        return rateLimitCapacity;
    }

    public long rateLimitRefillTokens() {
        return rateLimitRefillTokens;
    }

    public long rateLimitRefillPeriodSeconds() {
        return rateLimitRefillPeriodSeconds;
    }

    public boolean matches(String path) {
        return path.equals(pathPrefix) || path.startsWith(pathPrefix + "/");
    }

    public String resolveUpstreamUrl(String requestPath, String queryString) {
        String suffix;
        if (stripPrefix) {
            suffix = requestPath.substring(pathPrefix.length());
            if (suffix.isEmpty()) {
                suffix = "";
            }
        } else {
            suffix = requestPath;
        }
        String url = upstream + suffix;
        if (queryString != null && !queryString.isBlank()) {
            url = url + "?" + queryString;
        }
        return url;
    }

    private static String normalizePrefix(String prefix) {
        String p = prefix.endsWith("/") && prefix.length() > 1 ? prefix.substring(0, prefix.length() - 1) : prefix;
        if (!p.startsWith("/")) {
            p = "/" + p;
        }
        return p;
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
