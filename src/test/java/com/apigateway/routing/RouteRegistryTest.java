package com.apigateway.routing;

import com.apigateway.exception.RouteNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RouteRegistryTest {

    @Test
    void match_prefersLongestPrefix() {
        RouteRegistry registry = new RouteRegistry();
        registry.register(route("orders", "/api/orders"));
        registry.register(route("orders-admin", "/api/orders/admin"));

        assertEquals("orders-admin", registry.requireMatch("/api/orders/admin/x").id());
        assertEquals("orders", registry.requireMatch("/api/orders/1").id());
    }

    @Test
    void requireMatch_whenMissing_throws() {
        RouteRegistry registry = new RouteRegistry();
        assertThrows(RouteNotFoundException.class, () -> registry.requireMatch("/nope"));
    }

    @Test
    void resolveUpstreamUrl_stripsPrefix() {
        RouteDefinition route = new RouteDefinition(
                "orders", "/api/orders", "http://localhost:8080/upstream/orders",
                true, true, List.of("USER"), 10, 10, 60
        );
        assertEquals(
                "http://localhost:8080/upstream/orders/42?x=1",
                route.resolveUpstreamUrl("/api/orders/42", "x=1")
        );
    }

    private static RouteDefinition route(String id, String prefix) {
        return new RouteDefinition(id, prefix, "http://u/" + id, true, true, List.of("USER"), 10, 10, 60);
    }
}
