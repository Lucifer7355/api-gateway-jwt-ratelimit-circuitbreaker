package com.apigateway.filter;

/**
 * Chain of Responsibility node for the gateway pipeline.
 */
@FunctionalInterface
public interface GatewayFilter {

    void filter(GatewayContext context, GatewayFilterChain chain) throws Exception;

    default String name() {
        return getClass().getSimpleName();
    }
}
