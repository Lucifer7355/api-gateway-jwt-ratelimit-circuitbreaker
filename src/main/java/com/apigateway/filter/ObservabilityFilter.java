package com.apigateway.filter;

import com.apigateway.observability.GatewayMetrics;
import com.apigateway.routing.RouteRegistry;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Order(10)
public class ObservabilityFilter implements GatewayFilter {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String CORRELATION_ATTR = "correlationId";

    private final RouteRegistry routeRegistry;
    private final GatewayMetrics metrics;

    public ObservabilityFilter(RouteRegistry routeRegistry, GatewayMetrics metrics) {
        this.routeRegistry = routeRegistry;
        this.metrics = metrics;
    }

    @Override
    public void filter(GatewayContext context, GatewayFilterChain chain) throws Exception {
        String incoming = context.request().getHeader(CORRELATION_HEADER);
        String correlationId = (incoming == null || incoming.isBlank()) ? UUID.randomUUID().toString() : incoming;
        context.putAttribute(CORRELATION_ATTR, correlationId);
        context.response().setHeader(CORRELATION_HEADER, correlationId);
        MDC.put("correlationId", correlationId);

        String routeId = routeRegistry.match(context.path()).map(r -> r.id()).orElse("unknown");
        metrics.incrementRequests(routeId, context.method());

        try {
            chain.doFilter(context);
            int status = context.upstreamResponse() != null
                    ? context.upstreamResponse().getStatusCode().value()
                    : context.response().getStatus();
            metrics.recordLatency(routeId, context.method(), status, context.startedAtNanos());
        } catch (Exception ex) {
            metrics.incrementErrors(routeId, ex.getClass().getSimpleName());
            throw ex;
        } finally {
            MDC.remove("correlationId");
        }
    }
}
