package com.apigateway.filter;

import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class GatewayEngine {

    private final List<GatewayFilter> filters;

    public GatewayEngine(List<GatewayFilter> filters) {
        List<GatewayFilter> sorted = new ArrayList<>(filters);
        AnnotationAwareOrderComparator.sort(sorted);
        this.filters = List.copyOf(sorted);
    }

    public void execute(GatewayContext context) throws Exception {
        new GatewayFilterChain(filters).doFilter(context);
    }

    public List<String> pipeline() {
        return filters.stream().map(GatewayFilter::name).toList();
    }
}
