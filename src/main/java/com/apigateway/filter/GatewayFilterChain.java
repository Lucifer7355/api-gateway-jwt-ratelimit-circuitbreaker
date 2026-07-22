package com.apigateway.filter;

import java.util.List;
import java.util.Objects;

/**
 * Ordered filter pipeline. Each filter may short-circuit by not calling chain.doFilter.
 */
public final class GatewayFilterChain {

    private final List<GatewayFilter> filters;
    private int index;

    public GatewayFilterChain(List<GatewayFilter> filters) {
        this.filters = List.copyOf(Objects.requireNonNull(filters, "filters"));
    }

    public void doFilter(GatewayContext context) throws Exception {
        if (index < filters.size()) {
            GatewayFilter next = filters.get(index++);
            next.filter(context, this);
        }
    }
}
