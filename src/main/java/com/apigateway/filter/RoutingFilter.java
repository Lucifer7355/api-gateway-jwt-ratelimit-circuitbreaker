package com.apigateway.filter;

import com.apigateway.routing.RouteRegistry;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(20)
public class RoutingFilter implements GatewayFilter {

    private final RouteRegistry routeRegistry;

    public RoutingFilter(RouteRegistry routeRegistry) {
        this.routeRegistry = routeRegistry;
    }

    @Override
    public void filter(GatewayContext context, GatewayFilterChain chain) throws Exception {
        context.setRoute(routeRegistry.requireMatch(context.path()));
        chain.doFilter(context);
    }
}
