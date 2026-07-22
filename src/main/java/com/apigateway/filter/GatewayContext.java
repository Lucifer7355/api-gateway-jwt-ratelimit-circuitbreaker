package com.apigateway.filter;

import com.apigateway.auth.AuthenticatedUser;
import com.apigateway.ratelimit.RateLimitResult;
import com.apigateway.routing.RouteDefinition;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Mutable per-request context flowing through the filter chain.
 */
public final class GatewayContext {

    private final HttpServletRequest request;
    private final HttpServletResponse response;
    private final byte[] body;
    private final long startedAtNanos;
    private final Map<String, Object> attributes = new HashMap<>();

    private RouteDefinition route;
    private AuthenticatedUser user;
    private RateLimitResult rateLimitResult;
    private ResponseEntity<byte[]> upstreamResponse;
    private boolean completed;

    public GatewayContext(HttpServletRequest request, HttpServletResponse response, byte[] body, long startedAtNanos) {
        this.request = request;
        this.response = response;
        this.body = body == null ? new byte[0] : body;
        this.startedAtNanos = startedAtNanos;
    }

    public HttpServletRequest request() {
        return request;
    }

    public HttpServletResponse response() {
        return response;
    }

    public byte[] body() {
        return body;
    }

    public long startedAtNanos() {
        return startedAtNanos;
    }

    public String path() {
        return request.getRequestURI();
    }

    public String method() {
        return request.getMethod();
    }

    public RouteDefinition route() {
        return route;
    }

    public void setRoute(RouteDefinition route) {
        this.route = route;
    }

    public Optional<AuthenticatedUser> user() {
        return Optional.ofNullable(user);
    }

    public void setUser(AuthenticatedUser user) {
        this.user = user;
    }

    public RateLimitResult rateLimitResult() {
        return rateLimitResult;
    }

    public void setRateLimitResult(RateLimitResult rateLimitResult) {
        this.rateLimitResult = rateLimitResult;
    }

    public ResponseEntity<byte[]> upstreamResponse() {
        return upstreamResponse;
    }

    public void setUpstreamResponse(ResponseEntity<byte[]> upstreamResponse) {
        this.upstreamResponse = upstreamResponse;
        this.completed = true;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void putAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key) {
        return (T) attributes.get(key);
    }
}
