package com.apigateway.api;

import com.apigateway.circuitbreaker.CircuitBreaker;
import com.apigateway.circuitbreaker.CircuitBreakerRegistry;
import com.apigateway.filter.GatewayEngine;
import com.apigateway.ratelimit.RateLimiterFactory;
import com.apigateway.routing.RouteDefinition;
import com.apigateway.routing.RouteRegistry;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final RouteRegistry routeRegistry;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final GatewayEngine gatewayEngine;
    private final RateLimiterFactory rateLimiterFactory;

    public AdminController(
            RouteRegistry routeRegistry,
            CircuitBreakerRegistry circuitBreakerRegistry,
            GatewayEngine gatewayEngine,
            RateLimiterFactory rateLimiterFactory
    ) {
        this.routeRegistry = routeRegistry;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.gatewayEngine = gatewayEngine;
        this.rateLimiterFactory = rateLimiterFactory;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("routes", routeRegistry.all().size());
        body.put("rateLimitAlgorithm", rateLimiterFactory.defaultAlgorithm().name());
        body.put("pipeline", gatewayEngine.pipeline());
        return body;
    }

    @GetMapping("/routes")
    public List<Map<String, Object>> routes() {
        return routeRegistry.all().stream().map(this::toMap).toList();
    }

    @GetMapping("/circuits")
    public List<CircuitBreaker.CircuitBreakerSnapshot> circuits() {
        return circuitBreakerRegistry.all().stream().map(CircuitBreaker::snapshot).toList();
    }

    @PostMapping("/circuits/{routeId}/reset")
    public ResponseEntity<Map<String, String>> resetCircuit(@PathVariable String routeId) {
        circuitBreakerRegistry.reset(routeId);
        return ResponseEntity.ok(Map.of("routeId", routeId, "status", "RESET"));
    }

    private Map<String, Object> toMap(RouteDefinition route) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", route.id());
        map.put("pathPrefix", route.pathPrefix());
        map.put("upstream", route.upstream());
        map.put("authRequired", route.authRequired());
        map.put("requiredRoles", route.requiredRoles());
        map.put("rateLimitCapacity", route.rateLimitCapacity());
        return map;
    }
}
