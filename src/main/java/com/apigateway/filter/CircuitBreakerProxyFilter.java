package com.apigateway.filter;

import com.apigateway.circuitbreaker.CircuitBreaker;
import com.apigateway.circuitbreaker.CircuitBreakerRegistry;
import com.apigateway.exception.UpstreamException;
import com.apigateway.routing.RouteDefinition;
import com.apigateway.routing.UpstreamProxy;
import com.apigateway.routing.UpstreamUrlResolver;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
@Order(50)
public class CircuitBreakerProxyFilter implements GatewayFilter {

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final UpstreamProxy upstreamProxy;
    private final UpstreamUrlResolver upstreamUrlResolver;

    public CircuitBreakerProxyFilter(
            CircuitBreakerRegistry circuitBreakerRegistry,
            UpstreamProxy upstreamProxy,
            UpstreamUrlResolver upstreamUrlResolver
    ) {
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.upstreamProxy = upstreamProxy;
        this.upstreamUrlResolver = upstreamUrlResolver;
    }

    @Override
    public void filter(GatewayContext context, GatewayFilterChain chain) throws Exception {
        RouteDefinition route = context.route();
        CircuitBreaker breaker = circuitBreakerRegistry.getOrCreate(route.id());
        breaker.acquirePermission();

        String upstreamBase = upstreamUrlResolver.resolve(route.upstream());
        String upstreamUrl = resolveFullUrl(route, upstreamBase, context.path(), context.request().getQueryString());
        context.response().setHeader("X-Gateway-Route", route.id());
        context.response().setHeader("X-Upstream-Url", upstreamUrl);

        try {
            ResponseEntity<byte[]> response = upstreamProxy.forward(context.request(), upstreamUrl, context.body());
            if (response.getStatusCode().is5xxServerError()) {
                breaker.recordFailure();
            } else {
                breaker.recordSuccess();
            }
            context.setUpstreamResponse(response);
        } catch (UpstreamException ex) {
            breaker.recordFailure();
            throw ex;
        }

        // Terminal filter — do not continue the chain.
        chain.doFilter(context);
    }

    private static String resolveFullUrl(RouteDefinition route, String upstreamBase, String requestPath, String query) {
        String suffix;
        if (route.stripPrefix()) {
            suffix = requestPath.substring(route.pathPrefix().length());
        } else {
            suffix = requestPath;
        }
        String url = upstreamBase + suffix;
        if (query != null && !query.isBlank()) {
            url = url + "?" + query;
        }
        return url;
    }
}
