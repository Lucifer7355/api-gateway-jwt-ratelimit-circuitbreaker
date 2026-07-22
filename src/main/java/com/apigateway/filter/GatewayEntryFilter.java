package com.apigateway.filter;

import com.apigateway.exception.GatewayException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Servlet entrypoint that hands /api/** traffic to the custom gateway pipeline.
 */
@Component
public class GatewayEntryFilter extends OncePerRequestFilter implements Ordered {

    private final GatewayEngine gatewayEngine;
    private final ObjectMapper objectMapper;

    public GatewayEntryFilter(GatewayEngine gatewayEngine, ObjectMapper objectMapper) {
        this.gatewayEngine = gatewayEngine;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        CachedBodyHttpServletRequest wrapped = new CachedBodyHttpServletRequest(request);
        GatewayContext context = new GatewayContext(wrapped, response, wrapped.getCachedBody(), System.nanoTime());
        try {
            gatewayEngine.execute(context);
            writeUpstream(response, context.upstreamResponse());
        } catch (GatewayException ex) {
            writeError(response, ex.status(), ex.getMessage(), ex);
        } catch (Exception ex) {
            writeError(response, 500, "Internal gateway error: " + ex.getMessage(), null);
        }
    }

    private void writeUpstream(HttpServletResponse response, ResponseEntity<byte[]> upstream) throws IOException {
        if (upstream == null) {
            writeError(response, 502, "No upstream response", null);
            return;
        }
        response.setStatus(upstream.getStatusCode().value());
        upstream.getHeaders().forEach((name, values) -> {
            for (String value : values) {
                response.addHeader(name, value);
            }
        });
        byte[] body = upstream.getBody();
        if (body != null && body.length > 0) {
            response.getOutputStream().write(body);
        }
    }

    private void writeError(HttpServletResponse response, int status, String message, GatewayException ex) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message);
        payload.put("status", status);
        if (ex instanceof com.apigateway.exception.RateLimitExceededException rle) {
            response.setHeader("X-RateLimit-Limit", String.valueOf(rle.limit()));
            response.setHeader("X-RateLimit-Remaining", "0");
            response.setHeader("X-RateLimit-Reset", String.valueOf(rle.resetEpochSeconds()));
            response.setHeader("Retry-After", String.valueOf(Math.max(1, rle.resetEpochSeconds() - (System.currentTimeMillis() / 1000))));
        }
        if (ex instanceof com.apigateway.exception.CircuitOpenException coe) {
            payload.put("routeId", coe.routeId());
            payload.put("circuit", "OPEN");
        }
        objectMapper.writeValue(response.getOutputStream(), payload);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }
}
